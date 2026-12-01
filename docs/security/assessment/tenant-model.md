# Tenant and Role Security Model

## Decision and runtime status

- The setup choice is `SINGLE` (one organization) or `SHARED` (multiple
  organizations in one deployment); `SINGLE` is the default.
- `SINGLE` is the default runtime mode.
- `SHARED` supports tenant-scoped built-in user and role APIs when
  service-to-service authentication is disabled. Service clients are not
  tenant-bound, so shared mode rejects service-client JWTs and requires
  `app.security.service-auth.enabled=false`.
- User roles and permission authorities are stored in PostgreSQL. Redis caches
  the effective role/permission snapshot, while PostgreSQL authorization
  revisions ensure changes take effect on the next request. JWT role claims are
  not an authorization source.

## Single-organization role model

Migration
[`V8`](../../../src/main/resources/db/migration/V8__create_tenant_and_role_foundation.sql)
adds the foundation:

- `javara_users.identity_tenant_id` is introduced in V1; V8 adds its foreign
  keys after the tenant and membership tables exist. The email and pending-email
  indexes are also created in V1 with global or tenant-local uniqueness scopes.
- `javara_tenants` and `javara_tenant_memberships` associate users with an organization. In
  `SINGLE`, existing and new users are attached to the internal `default`
  organization.
- `javara_user_roles` stores built-in and custom role definitions.
- `javara_permissions` is the allow-list of capabilities that JAVARA endpoints can
  enforce. `javara_user_role_details` links roles to those permissions.
- `javara_user_role_assignments` links roles to a user's organization membership.
- Existing `USER` and `ADMIN` accounts are backfilled. The legacy `javara_users.role`
  value is retained for compatibility, but authorization uses role assignments
  and permission details.

Migration
[`V10`](../../../src/main/resources/db/migration/V10__configure_tenant_identity_and_registration.sql)
adds per-tenant onboarding policy fields:

- `identity_model` defaults to `GLOBAL`; `TENANT_LOCAL` is the alternative that
  will permit the same email address to identify separate accounts in different
  tenants.
- `registration_policy` defaults to `ADMIN_INVITE`; `SELF_SERVICE_VERIFIED`
  is the opt-in policy for verified self-registration.
- The database rejects changing `identity_model` after a tenant has a
  membership or invitation. Such a change requires an explicit data migration.
- Invitations store only a token hash, are tenant-bound, and have expiry and
  acceptance/revocation timestamps. Each invitation also stores its assigned
  role, defaulting to `USER`.

`make tenant-setup` creates a tenant with the selected identity and registration
policies, then emails an invitation to its first `TENANT_ADMIN`. The invitation
token is stored only as a SHA-256 hash and expires after seven days. The
`POST /api/v1/admin/tenant/invitations` endpoint lets tenant administrators
invite additional users. Invitees accept with
`POST /api/v1/auth/invitations/accept`, providing the token and a password;
the token proves control of the invited email address. Existing accounts must
also provide their current password. In `GLOBAL` mode an existing account can
join another tenant; in `TENANT_LOCAL` mode an account is scoped to the tenant.

self-service registration creates a verified `USER` only when that tenant uses
`SELF_SERVICE_VERIFIED`; `ADMIN_INVITE` remains the default. Tenant identity
model remains immutable after its first membership or invitation. In
`SHARED`, service clients remain disabled, and tenant roles cannot perform
global session administration or administrative password resets.

The built-in role definitions cannot be modified or deleted. `USER` remains a
baseline assignment; user role updates add it if it is omitted. Custom roles
may use only permissions in the catalog. Add new application capabilities
through reviewed code and database changes; arbitrary permission strings do
not grant access.

Migration V8 seeds `USER` with `auth:self` and `ADMIN` with the initial
permission catalog. An optional development-only
[`ACCOUNT_READER` seed](../../../examples/postgres/authorization/seed-dev.sql)
demonstrates a custom role with only `users:read`; it creates no user and
assigns the role to nobody. The [database seeding guide](../../guide/database-migrations-and-seeding.md)
shows how to run it and assign it deliberately through the role-management API.

When the built-in authentication API is enabled:

- `GET /api/v1/roles` and `GET /api/v1/roles/permissions`
- `POST /api/v1/roles`, `PUT /api/v1/roles/{key}`, and
  `DELETE /api/v1/roles/{key}`
- `GET /api/v1/users/{id}/roles` and `PUT /api/v1/users/{id}/roles`
- `GET /api/v1/admin/role-audit` reads paginated role-definition and role-assignment
  audit events for callers with tenant `roles:assign` or platform
  `platform:roles:manage`.

Role catalog changes require the separate `platform:roles:manage` authority;
tenant role assignments require `roles:assign`. The `make setup` bootstrap
account is recorded as a platform administrator. Built-in roles and the final
tenant role assigner are protected against removal. Role and permission changes
take effect on the next request, including for already-issued access tokens.
Global role-catalog changes are written to the platform audit stream and can be
read at `GET /api/v1/admin/platform/role-audit`; tenant assignment changes stay
in the tenant-scoped `GET /api/v1/admin/role-audit` stream.
Redis caches effective authorities for up to
five minutes. Each lookup first reads the tenant policy revision and the user's
membership revision from PostgreSQL, then checks Redis using a tenant-, user-,
and revision-specific key. A cache miss loads effective roles and permissions
from PostgreSQL. Updating a role's permissions advances the tenant policy
revision; changing a user's assignments or active/deleted state advances that
membership's revision in the same transaction. Old cache entries cannot match
the new revision and expire within five minutes. Redis read/write failures
fall back to PostgreSQL; database failures do not fall back to JWT claims.

New access tokens no longer contain a `roles` claim. Previously issued signed
tokens remain valid only while their session is active, and their role claim is
ignored; current authority is resolved from the PostgreSQL revision and
revision-matched Redis cache, with PostgreSQL as the source for cache misses.
If authoritative lookup fails, the request must not receive role-derived
authority from a token claim.

## Shared-mode security requirements

In `SHARED`, `X-Tenant-Key` selects an active tenant. It is only a selector:
authenticated user membership must authorize access within that tenant. The
request filter rejects unknown tenants and API requests missing the selector.
The deployment must still assess application-owned APIs and operational
systems against the isolation requirements below before exposing them to
untrusted tenants:

1. Tenant identity comes from authenticated, server-validated context. A
   caller-supplied tenant ID alone never grants access.
2. Every tenant-owned read, create, update, delete, list, search, export, and
   background operation is scoped to the authorized tenant. Missing or
   ambiguous context fails closed.
3. Authorization is evaluated for the user within that tenant. Service
   principals are not supported in shared mode. Cross-tenant administration,
   if supported, is separately granted, authenticated, and audited.
4. Tenant isolation is preserved in database queries and constraints,
   service-client credentials and scopes, caches, queues, files, rate limits,
   logs, backups, and error responses.
5. Onboarding, membership changes, offboarding, recovery, retention, export,
   and deletion preserve the same isolation boundary.
6. Tests prove permitted same-tenant access and denied cross-tenant access for
   each data-access path, including list/search, privileged operations, and
   concurrent requests. Service-client tokens must be rejected.

User list/detail reads, role assignments, authorization cache keys, revision
updates, invitation acceptance, and role-audit events use tenant context.
Migration V9 creates the role-audit table with tenant scope from the start.
The platform administrator is stored separately from tenant roles, and
platform role changes are written to a separate audit stream. Service clients
are not tenant-bound and remain disabled in shared mode; session management
and administrative password resets are likewise unavailable to tenant roles.
The startup readiness check requires the built-in authentication API and
resource-server validation, and rejects configurations that enable service
authentication.

Application-owned tables use the `javara_` prefix to distinguish them from
tables added by a consuming application. Spring-owned authorization and
WebAuthn persistence tables are also stored with this prefix; the application
adapts the framework JDBC operations to those names.

## Database mode lock and migration

At first startup, JAVARA records the selected mode in
`javara_installation_settings`. Subsequent startup checks require the
configuration to match the recorded value. Changing mode is a data migration,
not a configuration toggle. Do not edit the database marker manually to
bypass the startup check.

Migration V8 backfills users created by earlier migrations in this migration
set into the default organization and their `USER`/`ADMIN` role assignments.
All JAVARA-owned tables are created with the `javara_` prefix from their
initial migration; Flyway's `flyway_schema_history` retains its standard name.
This pre-release migration set is for a fresh, empty database and is not
compatible with databases carrying the previous unprefixed migration history.

## Assessment gate

`SHARED` tenancy is implemented in the repository. Do not present its tenant
isolation as security-verified until the model has been reviewed and the
isolation guarantees are supported by reproducible tests and assessment
evidence. Passing an assessment of the single-organization profile does not
prove shared-tenant isolation. Customer-specific regulations and production
configuration remain separate assessment inputs.
