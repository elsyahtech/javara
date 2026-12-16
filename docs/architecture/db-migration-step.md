# JAVARA Database Migration Plan

## Purpose and Scope

This document records the intended Flyway migration sequence for the **greenfield
conceptual ERD** in [`erd-architecture.md`](./erd-architecture.md), corresponding to the
draft V1–V15 SQL files. It is not a description of the current PostgreSQL branch.

The order follows foreign-key and lifecycle dependencies: installation and tenant
foundation first, then accounts and memberships, authorization, authentication, and
activity-event recording. Keep each migration focused and additive. Do not put
credentials, generated secrets, or environment-specific values in migration files.

## Initial Migration Sequence

| Version | Migration filename | Column Structure | Main objects / responsibility | Depends on |
| :--- | :--- | :--- | :--- | :--- |
| `V1` | `V1__create_installation_settings.sql` | - `settings_id` PK constrained to a fixed singleton value<br>- `tenancy_mode` (`SINGLE` / `SHARED`)<br>- `default_tenant_time_zone`<br>- `created_at`, `updated_at` | Create singleton `JAVARA_INSTALLATION_SETTINGS`. | — |
| `V2` | `V2__create_tenants.sql` | - `tenant_id` PK<br>- `tenant_key` UK<br>- `display_name`, `time_zone`, `status`, `identity_model`<br>- Timestamps and valid-value constraints | Create `JAVARA_TENANTS`. | — |
| `V3` | `V3__create_user_accounts.sql` | - `account_id` PK<br>- `email`, `password_hash` (nullable by auth source)<br>- `authentication_source`, `status`<br>- Nullable `identity_tenant_id` FK and `preferred_time_zone`<br>- Timestamps, optional `deleted_at` | Create `JAVARA_USER_ACCOUNTS`; enforce email uniqueness for non-deleted global and tenant-local accounts, regardless of status. | `V2` |
| `V4` | `V4__create_tenant_memberships.sql` | - Composite PK/FK: `(account_id, tenant_id)`<br>- `status`, `joined_at`, `updated_at`<br>- Ensure tenant-local identity and membership use the same tenant | Create `JAVARA_TENANT_MEMBERSHIPS`. | `V2`, `V3` |
| `V5` | `V5__create_platform_administrators.sql` | - `account_id` PK/FK<br>- `status`, `granted_at`<br>- Nullable `granted_by` FK | Create platform-admin grants, separate from tenant membership and roles. | `V3` |
| `V6` | `V6__create_permissions.sql` | - `permission_key` PK<br>- `description`, `status`<br>- Timestamps | Create the shared capability catalog referenced by Child API authorization policies. | — |
| `V7` | `V7__create_tenant_roles.sql` | - `role_id` PK, `tenant_id` FK<br>- `role_key`, `name`, `description`, `status`<br>- Timestamps<br>- Unique `(tenant_id, role_key)` and `(tenant_id, role_id)` | Create tenant-owned role definitions. | `V2` |
| `V8` | `V8__create_tenant_role_permissions.sql` | - Composite PK/FK: `(role_id, permission_key)`<br>- `created_at` | Create many-to-many role-to-permission links. | `V6`, `V7` |
| `V9` | `V9__create_membership_role_assignments.sql` | - Composite PK: `(account_id, tenant_id, role_id)`<br>- Composite FKs to membership and tenant-scoped role<br>- `assigned_by` FK, `assigned_at` | Assign roles only to memberships in the same tenant. | `V4`, `V7` |
| `V10` | `V10__create_tenant_invitations.sql` | - `invitation_id` PK, `tenant_id` FK<br>- `role_id` with tenant FK, `invited_by` FK<br>- `invited_email`, unique `token_hash`<br>- `expires_at`, `accepted_at`, `revoked_at` | Create tenant-scoped invitations; store only token hashes. | `V2`, `V3`, `V7` |
| `V11` | `V11__create_external_identities.sql` | - `external_identity_id` PK<br>- `issuer`, `subject`, `account_id` FK<br>- Nullable `tenant_id` FK, `linked_by` FK<br>- `linked_at`, `revoked_at`<br>- Uniqueness for active identity links | Link external identities globally or within a tenant. | `V2`, `V3` |
| `V12` | `V12__create_auth_sessions.sql` | - `session_id` PK, `account_id` FK<br>- `authenticated_at`, `last_activity_at`<br>- `expires_at`, `revoked_at`<br>- Authentication context | Persist account sessions and lifecycle state. | `V3` |
| `V13` | `V13__create_refresh_credentials.sql` | - `credential_id` PK, `session_id` FK<br>- Unique `token_hash`<br>- `created_at`, `expires_at`, `revoked_at` | Store refresh credentials by hash; never store the raw secret. | `V12` |
| `V14` | `V14__create_platform_activity_events.sql` | - `event_id` PK, `actor_account_id` FK<br>- `action`, `target_type`, `target_id`<br>- `occurred_at`, optional metadata | Record platform-level actions, including privileged cross-tenant activity. | `V3` |
| `V15` | `V15__create_tenant_activity_events.sql` | - `event_id` PK, `tenant_id` FK, `actor_account_id` FK<br>- `action`, `target_type`, `target_id`<br>- `occurred_at`, optional metadata | Record actions with explicit tenant scope. | `V2`, `V3` |

This sequence creates the core schema. MFA, email verification, password recovery,
external-IdP invitation details, and other optional authentication capabilities should be
added in later migrations after their flows and data-retention requirements are defined.

## Notes for `SINGLE` and `SHARED`

`SINGLE` and `SHARED` are installation modes, not separate schemas:

- In `SHARED`, a request supplies `X-Tenant-Key` to resolve its tenant context; the
  authorization logic then validates the account's membership and tenant-scoped role
  assignments in the shared database.
- In `SINGLE`, first-run application bootstrap creates one internal tenant and assigns it
  a stable generated tenant key. The Bootstrap Admin receives an active membership and
  Tenant Administrator role in this sole tenant; the same account retains its separate
  platform-root authority. Requests resolve the only tenant automatically and do not
  supply `X-Tenant-Key`. Membership and role assignments use the same schema as `SHARED`.
  Setup and runtime must preserve the invariant that exactly one internal tenant exists.
- In `SHARED`, first-run bootstrap creates no tenant. The Bootstrap Admin creates tenants
  through platform administration and assigns an initial Tenant Administrator to each.
- Platform administrator authority remains installation-wide; a tenant membership or role
  does not grant or replace that platform authority.

Both modes use the same schema and database model. The first-run setup flow records the
installation mode and initializes tenant data; Flyway migrations create the schema but do
not insert environment-specific tenant rows. A separate database per branch or Child API
may be an infrastructure choice, but the authorization source and integration mode for an
independently deployed Child API remain undecided.

## Dynamic Tenant Roles and Request-Time Authorization

Tenant roles are data, not hard-coded role names in controllers. An authorized Tenant
Admin creates, reads, updates, and deletes roles for their own tenant through JAVARA
endpoints, then assigns them to tenant memberships. A role is composed from permissions;
an account may have different roles in different tenants.

Login authenticates the identity and issues a JWT. For each protected request, the Child
API validates the JWT and account status, then resolves the tenant context. An active
Bootstrap Admin always has platform-level authority. In `SINGLE`, the Bootstrap Admin
also has membership and the Tenant Administrator role in the sole tenant; in `SHARED`,
platform authority does not imply membership in every tenant. Other tenant-scoped users
must have active membership, and the Child API maps the operation to a `permission_key`
using its capability policy before checking tenant-role permissions. PostgreSQL is
authoritative; Redis may cache authorization data.

Permission keys represent capabilities. Each Child API maps its operations to those
keys, while permission definitions, tenant role creation, and role-permission assignments
are managed only by the central JAVARA service through authorized endpoints. This
includes domain permission keys such as `order:*`. Child APIs do not expose CRUD for
roles or permissions; they validate the JAVARA token, map business operations to the
agreed permission keys, and check the user's authorization data through the connected
JAVARA database/Redis path. PostgreSQL is authoritative and Redis is a cache.

JAVARA supplies a curated baseline of tenant-administration permissions. Domain
permissions are assigned to roles as needed; newly defined permissions are not
automatically granted to every role. Deny when the required capability or active
membership cannot be established. Arbitrary database-configured endpoint mappings are
not part of this V1–V15 model.

A Child API deployed with an independent database cannot read the central JAVARA
authorization data. The supported authorization source and integration mode for that
deployment topology remain an open architecture decision; do not assume that a separate
database is automatically synchronized or authorization-ready.

The initial JWT contract is `sub`, `iss`, `aud`, `iat`, and `exp`. The `aud` identifies
the intended Child API. Tenant context and roles are resolved at request time rather than
being required in the token.

## Cache Is Not a Flyway Schema

Redis is an optional cache, not the source of truth for accounts, tenant memberships,
role definitions, assignments, permissions, or activity events. It does not need a Flyway
migration when used only as a cache.

At runtime, an authorization lookup can use a cache key scoped to the account, tenant,
and an authorization-policy revision. On a cache miss, load the authoritative membership,
roles, and permissions from the database, then cache the result. Role, permission,
assignment, or membership changes must advance the relevant revision or invalidate the
affected entries in the same logical operation. If Redis is unavailable, use the
authoritative database; if authorization cannot be established from the database, deny
the request rather than trusting stale token claims.

If a later design uses Redis as durable storage rather than a disposable cache, that is a
separate architecture decision and must not be hidden in this migration plan.

## Bootstrap and Seed Data

- Migrations create the schema; they must not contain a Bootstrap Admin password,
  production account, or other secret.
- During first-run application bootstrap, initialize the singleton installation setting.
  In `SINGLE` mode, create exactly one internal tenant with a stable generated key, then
  give the Bootstrap Admin an active membership and Tenant Administrator role in that
  tenant. This installation-specific tenant is created by bootstrap after Flyway, not as
  a static migration seed. Reject setup/runtime state that violates the one-tenant
  invariant.
- In `SHARED` mode, bootstrap creates no tenant. The Bootstrap Admin later provisions
  tenants and assigns their initial Tenant Administrators through platform operations.
- Provision the initial Bootstrap Admin through a deliberate first-run/bootstrap flow
  that obtains credentials from the locally generated, Git-ignored config with restricted
  file permissions; store only the password hash in the database and record the account
  in `JAVARA_PLATFORM_ADMINISTRATORS`. Never include the password in a migration.
- Seed only stable reference data required by every installation, and document whether
  it is platform-wide or tenant-owned. Do not seed example tenant content as production
  data.
- Ensure that tenant-role administration cannot grant or modify platform-superuser
  authority.

## Remaining Design Decisions Outside the V1–V15 Physical Contract

The following runtime and product decisions do not create a mismatch between the current
ERD and SQL. If a decision requires new entities, columns, or constraints, revise both
before treating the schema as frozen.

Record these decisions before finalizing runtime behavior:

1. Are tenant role definitions strictly tenant-owned, or should the platform provide
   read-only built-in role templates that tenants can copy? The current ERD/SQL model only
   tenant-owned role definitions.
2. What retention periods and operational state transitions apply to memberships,
   invitations, sessions, and activity events? The current schema records lifecycle
   timestamps and constraints but does not define retention jobs or all runtime
   transitions.
3. Which database branches must share the same logical model, and where may physical
   behavior differ?

## Validation Per Migration

For each migration, verify:

- A fresh database can migrate from zero through the new version.
- Foreign keys and unique constraints enforce tenant boundaries, not only application
  code.
- `SINGLE` creates exactly one internal tenant during setup and resolves it without a
  request header; `SHARED` resolves the request tenant from `X-Tenant-Key`.
- An active Bootstrap Admin has platform authority. In `SINGLE`, bootstrap also gives
  that account membership and the Tenant Administrator role in the sole tenant; in
  `SHARED`, platform authority does not imply membership in each tenant. Other
  tenant-scoped users require active membership and the permission assigned to their
  tenant role.
- An account cannot receive a tenant role without membership in that same tenant.
- Tenant administrators cannot read or change another tenant's role catalog or
  assignments.
- Tenant-scoped business records include `tenant_id`; repository/data-access logic
  enforces scope, request payloads cannot choose scope by themselves, and references
  cannot cross tenant boundaries.
- Bootstrap Admin authority is distinct from tenant roles, and its actions on tenant data
  are recorded in activity events.
- Reapplying or rolling forward follows the repository's Flyway policy; do not edit an
  already released migration to change its meaning.
