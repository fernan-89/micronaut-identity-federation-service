package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.thinklab.application.config.FederationProperties;
import com.thinklab.kit.data.DeclaredIndexes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which indexes the service asks the kit for. That MongoDB creates and obeys them is proved in the integration suite. */
class DeclaredIndexesTest {

    private static List<String> names(DeclaredIndexes declared, Predicate<IndexModel> which) {
        return declared.indexes().stream().filter(which).map(index -> index.getOptions().getName()).toList();
    }

    @Test
    @DisplayName("identity provider: every index keeps the name it has in the databases that already exist")
    void identityProviderIndexes() {
        IdentityProviderIndexes declared = new IdentityProviderIndexes();

        assertEquals(IdentityProviderMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("organisationId_1"), names(declared, index -> true));
        assertEquals(List.of("organisationId_1"), names(declared, index -> index.getOptions().isUnique()));
    }

    @Test
    @DisplayName("federated link: every index keeps the name it has in the databases that already exist")
    void federatedLinkIndexes() {
        FederatedLinkIndexes declared = new FederatedLinkIndexes();

        assertEquals(FederatedLinkMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("organisationId_1_issuer_1_subject_1_active", "organisationId_1_issuer_1_userId_1_active", "organisationId_1_createdAt_-1__id_-1"), names(declared, index -> true));
        assertEquals(List.of("organisationId_1_issuer_1_subject_1_active", "organisationId_1_issuer_1_userId_1_active"), names(declared, index -> index.getOptions().isUnique()));
        assertEquals(List.of("organisationId_1_issuer_1_subject_1_active", "organisationId_1_issuer_1_userId_1_active"), names(declared, index -> index.getOptions().getPartialFilterExpression() != null));
    }

    @Test
    @DisplayName("login transaction: every index keeps the name it has in the databases that already exist")
    void loginTransactionIndexes() {
        FederationProperties properties = new FederationProperties();
        properties.setTransactionTtlSeconds(90);
        LoginTransactionIndexes declared = new LoginTransactionIndexes(properties);

        assertEquals(LoginTransactionMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("createdAt_1_ttl"), names(declared, index -> true));
        assertEquals(List.of(), names(declared, index -> index.getOptions().isUnique()));
        assertEquals(List.of("createdAt_1_ttl"), names(declared, index -> Long.valueOf(90).equals(index.getOptions().getExpireAfter(TimeUnit.SECONDS))));
    }
}
