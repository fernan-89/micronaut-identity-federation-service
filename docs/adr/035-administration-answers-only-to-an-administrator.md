# ADR 035: The administration routes answer only to an administrator

## Status
Accepted (2026-12-29). Enforces what ADR-032 already decided.

## Context
ADR-032 says that everything but the two sign-in routes needs a token with the administrator role, and the README repeats it. The service relied on the generic check of the kit, which goes by HTTP method and cannot tell an administrative route from an ordinary one, so the decision was written but not enforced. The provider and its links decide who can sign in to an organisation and as whom, reading them included.

## Decision
- Every route of `IdentityProviderController` (provider and links, reads and audit log included) requires the role `ADMIN`. Any other role, `SERVICE` included, gets a 403 `ERR-FED-00403`: no service of the platform calls these routes.
- The rule is one guard in the controller, applied before the use case is called, so a refused call reads and writes nothing. It lives there, and not in each of the seven use cases, because it is the same for the whole controller.
- The role comes from `X-Role`, which the kit filter overwrites with the role of the verified token. With the security off (local development) there is no role and the check is skipped, as in `party-authentication` (its ADR-020 and ADR-024).
- The sign-in routes (`LoginController`) stay public.

## Consequences
- Positive: the code now does what the documentation says. `FederationAdministrationIT` reads the declared routes from the router, so a new administration route without the rule fails the build.
- Negative: a future screen that shows the provider to a non-administrator needs a route of its own.
