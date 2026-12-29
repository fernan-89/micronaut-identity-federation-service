package com.thinklab.infrastructure.adapter.in.web;

import com.thinklab.infrastructure.adapter.out.persistence.MongoContainer;
import com.thinklab.kit.security.JwtSigner;
import com.thinklab.kit.security.Role;
import io.micronaut.http.HttpMethod;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.MutableHttpRequest;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import io.micronaut.test.support.TestPropertyProvider;
import io.micronaut.web.router.Router;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Who may administer providers and links, over HTTP with the token security on and a real MongoDB: the role comes from
 * the signed token (the kit derives {@code X-Role} from it). The refused routes are read from the router, so a new
 * administration route without the rule fails here. (The hash service is the test double of FederationPersistenceIT.)
 */
@MicronautTest(packages = "com.thinklab", transactional = false)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FederationAdministrationIT implements TestPropertyProvider {

    private static final String BASE = "/identity-federation/v1";
    private static final Map<String, String> SETTINGS = Map.of("issuer", "https://login.example.com", "clientId", "client", "clientSecretRef", "OIDC_SECRET");

    @Override
    public Map<String, String> getProperties() {
        return Map.of(
                "mongodb.uri", MongoContainer.uri("it_identity_federation_administration_it"),
                "micronaut.server.port", "-1",
                "thinklab.security.enabled", "true");
    }

    @Inject
    @Client("/")
    HttpClient client;

    @Inject
    JwtSigner signer;

    @Inject
    Router router;

    /** A new one for each test: an organisation has at most one provider. */
    private UUID organisation;

    @BeforeEach
    void aNewOrganisation() {
        organisation = UUID.randomUUID();
    }

    private <T> MutableHttpRequest<T> as(Role role, MutableHttpRequest<T> request) {
        return request.bearerAuth(signer.issue(UUID.randomUUID().toString(), organisation.toString(), role, null))
                .header("X-Tenant-Id", organisation.toString());
    }

    private int statusOf(MutableHttpRequest<?> request) {
        try {
            return client.toBlocking().exchange(request).getStatus().getCode();
        } catch (HttpClientResponseException e) {
            return e.getStatus().getCode();
        }
    }

    private static Map<String, String> link(String subject) {
        return Map.of("userId", UUID.randomUUID().toString(), "subject", subject);
    }

    /** A valid body for the routes that take one; the others ignore it. */
    private static Map<String, String> bodyFor(String path) {
        return path.contains("/link/") ? link("sub-" + UUID.randomUUID()) : SETTINGS;
    }

    /** Every declared route of the service, "METHOD path", but the public sign-in ones. */
    private Set<String> administrationRoutes() {
        return router.uriRoutes()
                .filter(route -> Set.of(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE).contains(route.getHttpMethod()))
                .map(route -> route.getHttpMethod() + " " + route.getUriMatchTemplate().toPathString())
                .filter(route -> route.contains(" " + BASE) && !route.contains(" " + BASE + "/login/"))
                .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("every administration route answers 403 to any role but the administrator's")
    void otherRolesAreRefused(Role role) {
        Map<String, Integer> expected = new TreeMap<>();
        Map<String, Integer> answered = new TreeMap<>();
        for (String route : administrationRoutes()) {
            HttpMethod method = HttpMethod.valueOf(route.substring(0, route.indexOf(' ')));
            String path = route.substring(route.indexOf(' ') + 1).replace("{id}", UUID.randomUUID().toString());
            MutableHttpRequest<Object> request = HttpRequest.create(method, path);
            if (method != HttpMethod.GET) {
                request.body(bodyFor(path));
            }
            expected.put(route, 403);
            answered.put(route, statusOf(as(role, request)));
        }

        assertEquals(11, expected.size(), expected.keySet().toString());
        assertEquals(expected, answered);
    }

    @Test
    @DisplayName("an administrator registers a provider, enables it, links an identity, reads and revokes")
    void theAdministratorIsAllowed() {
        Map<?, ?> provider = client.toBlocking().retrieve(as(Role.ADMIN, HttpRequest.POST(BASE + "/initiate", SETTINGS)), Map.class);
        String id = BASE + "/" + provider.get("id");
        assertEquals(200, statusOf(as(Role.ADMIN, HttpRequest.GET(id + "/retrieve"))));
        assertEquals(204, statusOf(as(Role.ADMIN, HttpRequest.PUT(id + "/update", SETTINGS))));
        assertEquals(204, statusOf(as(Role.ADMIN, HttpRequest.PUT(id + "/control/enable", Map.of()))));

        Map<?, ?> created = client.toBlocking().retrieve(as(Role.ADMIN, HttpRequest.POST(BASE + "/link/initiate", link("sub-1"))), Map.class);
        String linkId = BASE + "/link/" + created.get("id");
        assertEquals(200, statusOf(as(Role.ADMIN, HttpRequest.GET(linkId + "/retrieve"))));
        assertEquals(204, statusOf(as(Role.ADMIN, HttpRequest.PUT(linkId + "/control/revoke", Map.of()))));

        assertEquals(204, statusOf(as(Role.ADMIN, HttpRequest.PUT(id + "/control/disable", Map.of()))));
        assertEquals(200, statusOf(as(Role.ADMIN, HttpRequest.GET(id + "/audit-log/retrieve"))));
        assertEquals(200, statusOf(as(Role.ADMIN, HttpRequest.GET(BASE + "/retrieve"))));
        assertEquals(200, statusOf(as(Role.ADMIN, HttpRequest.GET(BASE + "/link/retrieve"))));
    }

    @Test
    @DisplayName("the sign-in routes stay public")
    void signInStaysPublic() {
        assertEquals(404, statusOf(HttpRequest.GET(BASE + "/login/initiate?organisationId=" + UUID.randomUUID())));
    }
}
