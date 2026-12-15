# JAVARA Database Migration Plan

## Purpose and Scope

This document proposes an initial Flyway migration sequence for the **greenfield
conceptual ERD** in [`erd-architecture.md`](./erd-architecture.md). It is a planning
document, not executable SQL and not a description of the current PostgreSQL branch.
Migration versions and filenames below are proposed; confirm them when implementation
begins.

The order follows foreign-key and lifecycle dependencies: installation and tenant
foundation first, then accounts and memberships, authorization, authentication, and
auditing. Keep each migration focused and additive. Do not put credentials, generated
secrets, or environment-specific values in migration files.

## Proposed Initial Migration Sequence

| Version | Proposed filename | Column Structure | Main objects / responsibility | Depends on |
| :--- | :--- | :--- | :--- | :--- |
| `V1` | `create_installation_settings` | - `settings_id` PK constrained to a fixed singleton value<br>- `tenancy_mode` (`SINGLE` / `SHARED`)<br>- `created_at`, `updated_at` | Create singleton `JAVARA_INSTALLATION_SETTINGS`. | — |
| `V2` | `create_tenants` | - `tenant_id` PK<br>- `tenant_key` UK<br>- `display_name`, `status`, `identity_model`<br>- Timestamps and valid-value constraints | Create `JAVARA_TENANTS`. | `V1` |
| `V3` | `create_user_accounts` | - `account_id` PK<br>- `email`, `password_hash` (nullable by auth source)<br>- `authentication_source`, `status`<br>- Nullable `identity_tenant_id` FK<br>- Timestamps, optional `deleted_at` | Create `JAVARA_USER_ACCOUNTS`; define active-email uniqueness for global and tenant-local accounts. | `V2` |
| `V4` | `create_tenant_memberships` | - Composite PK/FK: `(account_id, tenant_id)`<br>- `status`, `joined_at`, `updated_at`<br>- Ensure tenant-local identity and membership use the same tenant | Create `JAVARA_TENANT_MEMBERSHIPS`. | `V2`, `V3` |
| `V5` | `create_platform_administrators` | - `account_id` PK/FK<br>- `status`, `granted_at`<br>- Nullable `granted_by` FK | Create platform-admin grants, separate from tenant membership and roles. | `V3` |
| `V6` | `create_permissions` | - `permission_key` PK<br>- `description`, `status`<br>- Timestamps | Create permission/capability catalog; decide whether capabilities are application-defined or policy-managed before this migration. | `V1` |
| `V7` | `create_tenant_roles` | - `role_id` PK, `tenant_id` FK<br>- `role_key`, `name`, `description`, `status`<br>- Timestamps<br>- Unique `(tenant_id, role_key)` and `(tenant_id, role_id)` | Create tenant-owned role definitions. | `V2` |
| `V8` | `create_tenant_role_permissions` | - Composite PK/FK: `(role_id, permission_key)`<br>- `created_at` | Create many-to-many role-to-permission links. | `V6`, `V7` |
| `V9` | `create_membership_role_assignments` | - Composite PK: `(account_id, tenant_id, role_id)`<br>- Composite FKs to membership and tenant-scoped role<br>- `assigned_by` FK, `assigned_at` | Assign roles only to memberships in the same tenant. | `V4`, `V7` |
| `V10` | `create_tenant_invitations` | - `invitation_id` PK, `tenant_id` FK<br>- `role_id` with tenant FK, `invited_by` FK<br>- `invited_email`, unique `token_hash`<br>- `expires_at`, `accepted_at`, `revoked_at` | Create tenant-scoped invitations; store only token hashes. | `V2`, `V3`, `V7` |
| `V11` | `create_external_identities` | - `external_identity_id` PK<br>- `issuer`, `subject`, `account_id` FK<br>- Nullable `tenant_id` FK, `linked_by` FK<br>- `linked_at`, `revoked_at`<br>- Uniqueness for active identity links | Link external identities globally or within a tenant. | `V2`, `V3` |
| `V12` | `create_auth_sessions` | - `session_id` PK, `account_id` FK<br>- `authenticated_at`, `last_activity_at`<br>- `expires_at`, `revoked_at`<br>- Authentication context | Persist account sessions and lifecycle state. | `V3` |
| `V13` | `create_refresh_credentials` | - `credential_id` PK, `session_id` FK<br>- Unique `token_hash`<br>- `created_at`, `expires_at`, `revoked_at` | Store refresh credentials by hash; never store the raw secret. | `V12` |
| `V14` | `create_platform_audit_events` | - `event_id` PK, `actor_account_id` FK<br>- `action`, `target_type`, `target_id`<br>- `occurred_at`, optional metadata | Record platform-level actions, including privileged cross-tenant activity. | `V3` |
| `V15` | `create_tenant_audit_events` | - `event_id` PK, `tenant_id` FK, `actor_account_id` FK<br>- `action`, `target_type`, `target_id`<br>- `occurred_at`, optional metadata | Record actions with explicit tenant scope. | `V2`, `V3` |

This sequence creates the core schema. MFA, email verification, password recovery,
external-IdP invitation details, and other optional authentication capabilities should be
added in later migrations after their flows and data-retention requirements are defined.

## Notes for `SINGLE` and `SHARED`

`SINGLE` and `SHARED` are installation modes, not separate schemas:

- In `SHARED`, a request resolves an explicit tenant context, then validates the account's
  membership and tenant-scoped role assignments.
- In `SINGLE`, the user should not need to choose a tenant. The application can resolve
  the installation's sole organization internally, if the final model uses a tenant row
  for that organization.
- Platform administrators remain installation-wide and are not represented as members
  or role assignments in every tenant.

**Design decision required before `V1`:** decide whether `SINGLE` still has one internal
tenant/organization row or whether it omits tenant records entirely. The current
conceptual ERD uses tenant entities for both modes but does not yet specify how the
single organization is created or resolved. Prefer one consistent schema with mode-aware
request behavior unless a real requirement justifies different physical schemas.

## Dynamic Tenant Roles and Authorization

Tenant roles are data, not hard-coded role names in controllers. A Tenant Admin creates,
reads, updates, and deletes roles for their own tenant, then assigns them to tenant
memberships. A role is composed from permissions; an account may have different roles in
different tenants.

The application still needs a defined way to decide what operation a request is allowed
to perform. The current conceptual ERD includes `JAVARA_PERMISSIONS`, but it does not yet
show how a permission maps to an API operation or application capability.

**Design decision required before `V6`:**

1. If permissions are a reviewed catalog of capabilities supported by the application,
   seed or register that catalog deliberately, then let tenant administrators compose
   tenant-specific roles from it. Controllers/policies enforce the capability; they do
   not hard-code role names.
2. If tenant administrators must create arbitrary permissions and map them to endpoints
   without code changes, add a policy/operation mapping model to the ERD before creating
   the permission migration. The runtime must enforce those policies on every request
   and data operation, with deny-by-default behavior. Merely storing permission strings
   in the database does not secure an endpoint.

Do not silently treat these two models as equivalent. The first is dynamic role
composition over application-defined capabilities; the second is a database-driven
authorization policy engine and has substantially broader security and migration scope.

## Cache Is Not a Flyway Schema

Redis is an optional cache, not the source of truth for accounts, tenant memberships,
role definitions, assignments, permissions, or audit events. It does not need a Flyway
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
- Provision the initial Bootstrap Admin through a deliberate first-run/bootstrap flow
  that obtains credentials from a protected deployment secret and records the account
  in `JAVARA_PLATFORM_ADMINISTRATORS`.
- Seed only stable reference data required by every installation, and document whether
  it is platform-wide or tenant-owned. Do not seed example tenant content as production
  data.
- Ensure that tenant-role administration cannot grant or modify platform-superuser
  authority.

## Before Writing `V1`

Resolve and record these decisions so table constraints and migrations do not encode
ambiguous behavior:

1. Does `SINGLE` create one internal tenant row, or does it use a schema without tenants?
2. Are permissions an application-defined capability catalog or arbitrary
   database-configured endpoint policies?
3. Are tenant role definitions strictly tenant-owned, or can the platform provide
   read-only built-in role templates that tenants copy?
4. Which identity uniqueness rules apply to global accounts, tenant-local accounts,
   and external IdP links?
5. Which state transitions, retention periods, and deletion rules apply to memberships,
   invitations, sessions, and audit events?
6. Which database branches must share the same logical model, and where may physical
   behavior differ?

## Validation Per Migration

For each migration, verify:

- A fresh database can migrate from zero through the new version.
- Foreign keys and unique constraints enforce tenant boundaries, not only application
  code.
- The `SINGLE` and `SHARED` modes both initialize and resolve tenant context as designed.
- An account cannot receive a tenant role without membership in that same tenant.
- Tenant administrators cannot read or change another tenant's role catalog or
  assignments.
- Bootstrap Admin authority is distinct from tenant roles and is explicitly audited when
  it acts on tenant data.
- Reapplying or rolling forward follows the repository's Flyway policy; do not edit an
  already released migration to change its meaning.