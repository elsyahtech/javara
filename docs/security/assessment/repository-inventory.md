# Preliminary Repository Evidence Inventory

## Status and baseline

This is an initial source inventory, not a completed security assessment.
No requirement is marked as passing or failing.

- Assessed source commit: `aacdb7858552fe2cfd35eb40ae04808d0e33c120`
- ASVS baseline: v5.0.0 Level 3
- Inventory date: 2026-11-24
- Scope and limitations: [assessment scope](scope.md)

## Multi-company capability

### Observation

No explicit tenant, company, organization, or multi-tenant identifiers were
found in the initial search of `src/main/java`, `src/main/resources`, and
`src/test/java`. The inspected persistence model and queries also show no
company boundary:

- [`UserEntity`](../../../src/main/java/com/elsyah/tech/javara/entity/user/UserEntity.java)
  contains user identity, credentials, role, status, and timestamps, but no
  tenant/company association.
- [User schema migration](../../../src/main/resources/db/migration/V1__create_user.sql)
  defines a global `javara_users` table without a tenant/company key or membership
  table; its active-email unique index is global rather than tenant-scoped.
- [`UserRepository`](../../../src/main/java/com/elsyah/tech/javara/repository/user/UserRepository.java)
  has user queries without a tenant parameter; `findAllUsersPage` lists users
  globally.
- [Refresh-token migration](../../../src/main/resources/db/migration/V2__create_refresh_tokens.sql)
  associates refresh tokens with a user, not a company.
- [OAuth client migration](../../../src/main/resources/db/migration/V3__create_oauth2_client_credentials.sql)
  defines OAuth clients and authorizations without a company/tenant association;
  client IDs are unique globally.

This is a bounded repository observation, not proof that no external
integration or customer-specific extension can add tenancy outside the
assessed baseline.

### Current worktree update

The current worktree adds tenant/membership schema and role/permission
assignments in V8, identity/registration policies and role-bearing invitations
in V10, and tenant-scoped user/role behavior. In `SHARED`, built-in user and
role APIs use tenant context; service-to-service authentication must be
disabled because service clients are not tenant-bound. Application-owned data
and operational systems still require their own tenant-isolation design and
verification. These changes are not part of the pinned assessment baseline and
are not, by themselves, a completed security assessment or proof of end-to-end
isolation.

### Preliminary interpretation

The assessed baseline does not provide repository evidence of a multi-company
tenant-isolation model. Treat multi-company support as **not yet evidenced** and
do not make a customer-facing isolation claim based on this code alone. This is
a product capability gap to resolve and verify; it is not, by itself, an ASVS
pass/fail determination or a confirmed vulnerability.

The product owner selected shared multi-tenancy as the target on 2026-11-24.
The product owner also selected one global user identity with membership in
multiple companies. These are target decisions only; the assessed source commit
has no tenant membership model. Before implementation can be verified, define
the isolation boundary for users, service clients, authorization data,
configuration, logs, and backups.

## Security evidence candidates for later verification

These are source locations to assess next. Their presence does not establish
that any requirement is satisfied:

- API authorization, stateless sessions, CSRF, and security headers:
  [`ApiSecurityConfiguration`](../../../src/main/java/com/elsyah/tech/javara/middleware/security/ApiSecurityConfiguration.java).
- JWT transport and key/TTL configuration:
  [`JwtProperties`](../../../src/main/java/com/elsyah/tech/javara/middleware/security/JwtProperties.java)
  and [`JwtTokenConfiguration`](../../../src/main/java/com/elsyah/tech/javara/middleware/security/JwtTokenConfiguration.java).
- Login, refresh, logout, and refresh-token rotation:
  [`AuthService`](../../../src/main/java/com/elsyah/tech/javara/service/auth/AuthService.java)
  and [`AuthController`](../../../src/main/java/com/elsyah/tech/javara/controller/auth/AuthController.java).
- Service-client authorization:
  [`ServiceAuthorizationServerConfiguration`](../../../src/main/java/com/elsyah/tech/javara/middleware/security/ServiceAuthorizationServerConfiguration.java).
- Password hashing and legacy hash verification:
  [`PasswordHashService`](../../../src/main/java/com/elsyah/tech/javara/utils/security/PasswordHashService.java).
- Existing authorization and cookie integration tests:
  [`SecurityAuthorizationIntegrationTests`](../../../src/test/java/com/elsyah/tech/javara/integration/SecurityAuthorizationIntegrationTests.java)
  and [`CookieSecurityIntegrationTests`](../../../src/test/java/com/elsyah/tech/javara/integration/CookieSecurityIntegrationTests.java).

## Next repository assessment step

Review the detailed [shared multi-tenant security decision](tenant-model.md)
and resolve its remaining design questions before implementation. Then verify
authentication, authorization, token lifecycle, and API security behavior
against the versioned ASVS requirements, recording the exact source/test
evidence and leaving unverified controls as `Pending`.

## Current documentation pointers

Added 2026-12-02 as navigation only; these links do not change the pinned
assessment baseline or historical observations:

- Current feature/source/test mapping:
  [Feature Catalog](../../FEATURE-CATALOG.md).
- Current tenancy behavior:
  [Tenancy and roles guide](../../guide/tenancy-and-roles.md).
- Bounded source-to-documentation reconciliation:
  [Documentation consistency assessment](../../DOCUMENTATION-CONSISTENCY.md).
