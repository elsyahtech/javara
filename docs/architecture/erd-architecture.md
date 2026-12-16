# JAVARA ERD Architecture

## Purpose and Scope

The diagrams below show the logical entities and relationships. The PostgreSQL physical
schema contract for migrations V1–V15 is specified in
[PostgreSQL Physical Schema](#postgresql-physical-schema-v1v15); that section is the
authoritative mapping for SQL types, nullability, defaults, keys, checks, indexes, and
delete behavior.

The model covers platform administration, tenant membership and authorization, account
identity, external identity links, and authentication sessions. It does not define
application-specific business data: products built on JAVARA add their own domain
entities and connect tenant-owned records to the appropriate tenant. Tenant separation is
logical: in `SHARED` mode the tenant data can reside in the same JAVARA PostgreSQL
database; separate databases per tenant or Child API are not implied.

## Platform, Tenants, and Authorization

```mermaid
erDiagram
    JAVARA_USER_ACCOUNTS {
        UUID account_id PK
        string email
        string password_hash "nullable for external authentication"
        UUID identity_tenant_id FK "nullable for global account"
        string authentication_source
        string status
        timestamp created_at
        timestamp updated_at
        timestamp deleted_at
    }

    JAVARA_TENANTS {
        UUID tenant_id PK
        string tenant_key UK
        string display_name
        string identity_model
        string status
        timestamp created_at
        timestamp updated_at
    }

    JAVARA_TENANT_MEMBERSHIPS {
        UUID account_id PK, FK
        UUID tenant_id PK, FK
        string status
        timestamp joined_at
        timestamp updated_at
    }

    JAVARA_PLATFORM_ADMINISTRATORS {
        UUID account_id PK, FK
        string status
        timestamp granted_at
        UUID granted_by FK "nullable"
    }

    JAVARA_TENANT_ROLES {
        UUID role_id PK
        UUID tenant_id FK
        string role_key
        string name
        string description
        string status
        timestamp created_at
        timestamp updated_at
    }

    JAVARA_PERMISSIONS {
        string permission_key PK
        string description
        string status
        timestamp created_at
        timestamp updated_at
    }

    JAVARA_TENANT_ROLE_PERMISSIONS {
        UUID role_id PK, FK
        string permission_key PK, FK
        timestamp created_at
    }

    JAVARA_MEMBERSHIP_ROLE_ASSIGNMENTS {
        UUID account_id PK, FK
        UUID tenant_id PK, FK
        UUID role_id PK, FK
        UUID assigned_by FK
        timestamp assigned_at
    }

    JAVARA_TENANT_INVITATIONS {
        UUID invitation_id PK
        UUID tenant_id FK
        UUID role_id FK
        UUID invited_by FK
        string invited_email
        string token_hash UK
        timestamp expires_at
        timestamp accepted_at
        timestamp revoked_at
    }

    JAVARA_INSTALLATION_SETTINGS {
        UUID settings_id PK "fixed singleton value"
        string tenancy_mode
        timestamp created_at
        timestamp updated_at
    }

    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_TENANT_MEMBERSHIPS : joins
    JAVARA_TENANTS ||--o{ JAVARA_TENANT_MEMBERSHIPS : contains
    JAVARA_TENANTS o|--o{ JAVARA_USER_ACCOUNTS : scopes_local_identity
    JAVARA_USER_ACCOUNTS ||--o| JAVARA_PLATFORM_ADMINISTRATORS : receives_platform_access
    JAVARA_USER_ACCOUNTS o|--o{ JAVARA_PLATFORM_ADMINISTRATORS : granted_by
    JAVARA_TENANTS ||--o{ JAVARA_TENANT_ROLES : defines
    JAVARA_TENANT_MEMBERSHIPS ||--o{ JAVARA_MEMBERSHIP_ROLE_ASSIGNMENTS : receives
    JAVARA_TENANT_ROLES ||--o{ JAVARA_MEMBERSHIP_ROLE_ASSIGNMENTS : assigned
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_MEMBERSHIP_ROLE_ASSIGNMENTS : assigned_by
    JAVARA_TENANT_ROLES ||--o{ JAVARA_TENANT_ROLE_PERMISSIONS : grants
    JAVARA_PERMISSIONS ||--o{ JAVARA_TENANT_ROLE_PERMISSIONS : included_in
    JAVARA_TENANTS ||--o{ JAVARA_TENANT_INVITATIONS : issues
    JAVARA_TENANT_ROLES ||--o{ JAVARA_TENANT_INVITATIONS : grants_on_acceptance
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_TENANT_INVITATIONS : invited_by
```

### Constraints and Nullability

- `JAVARA_INSTALLATION_SETTINGS` is a singleton: `settings_id` is constrained to its
  fixed singleton value, and `tenancy_mode` is limited to `SINGLE` or `SHARED`.
- `JAVARA_TENANTS.tenant_key` is unique; `status` and `identity_model` accept only
  defined values.
- `JAVARA_USER_ACCOUNTS.password_hash` is nullable for externally authenticated
  accounts. `identity_tenant_id` is nullable for a global account and references
  `JAVARA_TENANTS`. `deleted_at` is nullable; email uniqueness applies to non-deleted
  accounts within their respective global or tenant-local identity scope, regardless of
  whether account `status` is `ACTIVE`, `SUSPENDED`, or `DISABLED`.
- `JAVARA_TENANT_MEMBERSHIPS` has a composite primary key `(account_id, tenant_id)`.
  A tenant-local account's `(account_id, identity_tenant_id)` must also reference that
  membership key, ensuring its identity scope matches its membership tenant.
- `JAVARA_TENANT_ROLES` has a primary key `role_id`, a tenant foreign key, and unique
  keys `(tenant_id, role_key)` and `(tenant_id, role_id)`.
- `JAVARA_TENANT_ROLE_PERMISSIONS` has a composite primary key and foreign keys
  `(role_id, permission_key)`.
- `JAVARA_MEMBERSHIP_ROLE_ASSIGNMENTS` has a composite primary key
  `(account_id, tenant_id, role_id)` and composite foreign keys to both the membership
  `(account_id, tenant_id)` and tenant-scoped role `(tenant_id, role_id)`.
- `JAVARA_TENANT_INVITATIONS` has a unique `token_hash` and a composite foreign key
  `(tenant_id, role_id)` so an invitation cannot grant another tenant's role. Its
  `accepted_at` and `revoked_at` are nullable lifecycle timestamps.
- `JAVARA_EXTERNAL_IDENTITIES` permits a nullable `tenant_id` for global links and
  enforces uniqueness of active links by `(issuer, subject)` globally or by
  `(issuer, subject, tenant_id)` within a tenant. `revoked_at` is nullable.
- Session and refresh-credential revocation timestamps are nullable. Refresh token hashes
  are unique. Activity-event metadata is optional.

### How to Read This Model

- **Account is an identity, not a tenant.** `javara_user_accounts` represents a person or
  principal that can authenticate. A tenant is an organization or branch context; it is
  modeled separately in `javara_tenants`.
- **Global and tenant-local identity:** A global account can have memberships in multiple
  tenants. A tenant-local account is scoped to one tenant through `identity_tenant_id`.
  The tenant's `identity_model` determines which identity model applies. Global login
  resolves by globally unique email. Tenant-local login in `SHARED` requires a
  `tenant_key` lookup hint; in `SINGLE`, the sole tenant is implicit. The hint scopes
  identity lookup only and does not grant tenant access.
- **Membership is the tenant access relationship.** An account receives tenant-scoped
  roles through its membership. A tenant role assignment must refer to the same tenant as
  both the membership and the role.
- **Tenant consistency is enforced with composite constraints:** tenant roles expose a
  unique `(tenant_id, role_id)` key; role assignments reference both the membership
  `(account_id, tenant_id)` and the role `(tenant_id, role_id)`. Invitations also pair
  their `tenant_id` with `role_id`, preventing an invitation from granting a role owned by
  another tenant.
- **Tenant roles belong to a tenant.** Tenant administrators manage members and roles
  within their own tenant. Permission definitions describe capabilities; tenant role
  permissions and membership role assignments determine their effective use. Definitions
  for all permission keys, tenant roles, and role-permission mappings are managed centrally
  by JAVARA through authorized endpoints. Child APIs do not provide role/permission CRUD;
  they map business operations to the agreed permission keys and check authorization data
  through the connected JAVARA database/Redis path. JAVARA provides a curated baseline of
  tenant-administration permissions; domain permission keys are assigned explicitly, not
  automatically granted to every role.
- **Bootstrap Admin is a platform superuser.** `javara_platform_administrators` grants
  platform-level authority directly to an account; it is not a tenant role or a tenant
  membership. A Bootstrap Admin does not need to be enrolled in every tenant to hold
  platform authority, and can technically access or change data across tenants.
- **Tenant isolation has a defined limit.** Membership and tenant authorization isolate
  ordinary tenant users from one another. They do not prevent the platform superuser from
  reaching tenant data. Tenant administrators remain responsible for their tenant's
  day-to-day content and business operations.
- **Installation settings are global.** `SINGLE` or `SHARED` describes the installation,
  not an individual tenant. All tenants in `SHARED` mode are logical data scopes in the
  same JAVARA database, not separate databases. A request's `X-Tenant-Key` selects the
  tenant context; JAVARA must still validate membership and authorization. `SINGLE` mode
  creates exactly one internal tenant during setup; its users are members of that tenant
  and requests resolve it without a tenant header. Redis is an optional cache and is not
  represented as a persistent entity in this ERD.

## External Identity and Sessions

```mermaid
erDiagram
    JAVARA_USER_ACCOUNTS {
        UUID account_id PK
        string email
    }

    JAVARA_TENANTS {
        UUID tenant_id PK
        string tenant_key UK
    }

    JAVARA_EXTERNAL_IDENTITIES {
        UUID external_identity_id PK
        string issuer
        string subject
        UUID account_id FK
        UUID tenant_id FK
        UUID linked_by FK
        timestamp linked_at
        timestamp revoked_at
    }

    JAVARA_AUTH_SESSIONS {
        UUID session_id PK
        UUID account_id FK
        timestamp authenticated_at
        timestamp last_activity_at
        timestamp expires_at
        timestamp revoked_at
        string authentication_context
    }

    JAVARA_REFRESH_CREDENTIALS {
        UUID credential_id PK
        UUID session_id FK
        string token_hash UK
        timestamp created_at
        timestamp expires_at
        timestamp revoked_at
    }

    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_EXTERNAL_IDENTITIES : links
    JAVARA_TENANTS o|--o{ JAVARA_EXTERNAL_IDENTITIES : scopes_identity_link
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_EXTERNAL_IDENTITIES : linked_by
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_AUTH_SESSIONS : authenticates
    JAVARA_AUTH_SESSIONS ||--o{ JAVARA_REFRESH_CREDENTIALS : renews_with
```

The external IdP proves the user's identity. JAVARA resolves that identity to a local
account and issues a JAVARA-signed access token. The external identity link uses the
IdP's issuer and subject; it may be global or tenant-scoped. The IdP itself is an external
system, not a JAVARA database entity. `linked_at` records when the link was made; nullable
`revoked_at` marks a revoked link.

`JAVARA_AUTH_SESSIONS` records `authenticated_at`, `last_activity_at`, `expires_at`,
nullable `revoked_at`, and `authentication_context`. Refresh credentials record
`created_at`, `expires_at`, nullable `revoked_at`, and a unique `token_hash`. This model
assumes refresh credentials are stored as hashes and access tokens are signed tokens
rather than rows in an access-token table. Final token and session persistence rules
depend on the authentication implementation.

### Request-Time Authorization and Tenant Context

Login authenticates the identity and issues the token; a tenant hint, when needed for
tenant-local account lookup, does not select an authorized tenant or evaluate tenant
roles. On each protected request, the Child API:

1. Validates the JWT and resolves the stable user identity from `sub`.
2. Resolves tenant context: `X-Tenant-Key` in `SHARED` mode, or the exactly-one
   automatically created internal tenant in `SINGLE` mode.
3. Checks that the account is active and whether it has an active
   `JAVARA_PLATFORM_ADMINISTRATORS` grant.
4. An active Bootstrap Admin is authorized by platform-level authority and does not
   require tenant membership. Other users must have an active membership in the resolved
   tenant.
5. For ordinary tenant users, maps the Child API operation to its required
   `permission_key`, then checks the user's tenant role assignments and permissions.

The tenant context still scopes which tenant's data a request addresses, including a
Bootstrap Admin's request; it does not limit that administrator's platform authority.

The initial JWT contract includes `sub` (JAVARA user account identity), `iss` (JAVARA
Authentication), `aud` (intended Child API), `iat`, and `exp`. Tenant scope and role
assignments are resolved at request time, not required as JWT claims. PostgreSQL is
authoritative for membership and role/permission data; Redis may cache those lookups.
The Child API maps its business operations to permission keys, while centrally managed
JAVARA authorization data determines whether the user has the capability. If a Child API
uses an independent database, its authorization-data source and integration mode remain
to be decided.

### Tenant-Scoped Business Data Contract

Every tenant-scoped business record added by a Child API must:

- contain a `tenant_id`;
- be queried within the tenant context resolved for the request;
- never trust a request-body `tenant_id` as the sole source of scope;
- prevent references across tenants, using tenant-aware foreign keys or equivalent
  integrity checks; and
- enforce tenant isolation in repositories/data-access logic, not only in request
  middleware.

These are requirements for product-specific domain schemas; those business tables are
intentionally outside the core V1–V15 ERD.

## Recording Platform and Tenant Actions

The platform and tenant scopes should have distinguishable activity records. This is
especially important because the Bootstrap Admin can exercise authority across tenants.
The following entities are a design recommendation, not a claim about an existing schema:

```mermaid
erDiagram
    JAVARA_USER_ACCOUNTS {
        UUID account_id PK
    }

    JAVARA_TENANTS {
        UUID tenant_id PK
    }

    JAVARA_PLATFORM_ACTIVITY_EVENTS {
        UUID event_id PK
        UUID actor_account_id FK
        string action
        string target_type
        string target_id
        timestamp occurred_at
        json metadata
    }

    JAVARA_TENANT_ACTIVITY_EVENTS {
        UUID event_id PK
        UUID tenant_id FK
        UUID actor_account_id FK
        string action
        string target_type
        string target_id
        timestamp occurred_at
        json metadata
    }

    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_PLATFORM_ACTIVITY_EVENTS : performs
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_TENANT_ACTIVITY_EVENTS : performs
    JAVARA_TENANTS ||--o{ JAVARA_TENANT_ACTIVITY_EVENTS : scopes
```

Platform-level events should make privileged cross-tenant activity identifiable. A
tenant-scoped event records the tenant context in which the operation occurred. Event
retention, tamper resistance, and access controls must be designed as part of the
implementation.

## Implementation Boundary

The diagrams define JAVARA's proposed logical entities and relationships. The
PostgreSQL Physical Schema section specifies the matching physical form for migrations
V1–V15; together, they are the greenfield PostgreSQL schema contract. This does not claim
that a released or deployed JAVARA installation already uses this schema. Other database
branches should preserve the logical model while expressing equivalent physical
constraints in their own database dialects.

## PostgreSQL Physical Schema (V1–V15)

This section records the PostgreSQL physical choices used by the corresponding V1–V15
migration files. `NOT NULL` is stated explicitly; primary-key columns are implicitly
non-null. All timestamps use `TIMESTAMPTZ`. Defaults shown are database defaults. The
`updated_at` columns have an insert default only; automatic update behavior must be
implemented by application code or a separately defined trigger.

### V1 — `javara_installation_settings`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `settings_id` | `UUID` | PK; defaults to `00000000-0000-0000-0000-000000000001`; CHECK requires this fixed value |
| `tenancy_mode` | `VARCHAR(16)` | NOT NULL; CHECK in `SINGLE`, `SHARED` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

The fixed primary-key value permits at most one row; V1 does not insert a settings row.

### V2 — `javara_tenants`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `tenant_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `tenant_key` | `VARCHAR(64)` | NOT NULL; UNIQUE |
| `display_name` | `VARCHAR(160)` | NOT NULL |
| `identity_model` | `VARCHAR(24)` | NOT NULL; defaults to `GLOBAL`; CHECK in `GLOBAL`, `TENANT_LOCAL` |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `SUSPENDED` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

### V3 — `javara_user_accounts`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `account_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `email` | `VARCHAR(320)` | NOT NULL |
| `password_hash` | `VARCHAR(255)` | NULL allowed |
| `identity_tenant_id` | `UUID` | NULL allowed; FK to `javara_tenants.tenant_id`, ON DELETE RESTRICT |
| `authentication_source` | `VARCHAR(16)` | NOT NULL; CHECK in `LOCAL`, `EXTERNAL` |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `SUSPENDED`, `DISABLED` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `deleted_at` | `TIMESTAMPTZ` | NULL allowed |

The credential CHECK requires `password_hash` unless `authentication_source = 'EXTERNAL'`.
Unique indexes are:

- `uq_user_accounts_global_email_not_deleted`: `LOWER(email)` where
  `identity_tenant_id IS NULL AND deleted_at IS NULL`.
- `uq_user_accounts_tenant_email_not_deleted`: `(identity_tenant_id, LOWER(email))` where
  `identity_tenant_id IS NOT NULL AND deleted_at IS NULL`.
- `idx_user_accounts_identity_tenant`: `identity_tenant_id` where it is not null.

The unique email indexes apply to every non-deleted account, regardless of account
`status`.

### V4 — `javara_tenant_memberships`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `account_id` | `UUID` | NOT NULL; part of composite PK; FK to `javara_user_accounts.account_id`, ON DELETE CASCADE |
| `tenant_id` | `UUID` | NOT NULL; part of composite PK; FK to `javara_tenants.tenant_id`, ON DELETE CASCADE |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `SUSPENDED` |
| `joined_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

The composite primary key is `(account_id, tenant_id)`. V4 also adds a deferred,
initially-deferred FK from `javara_user_accounts(account_id, identity_tenant_id)` to
`javara_tenant_memberships(account_id, tenant_id)`; its default delete action is NO
ACTION. Index: `idx_tenant_memberships_tenant_status` on `(tenant_id, status)`.

### V5 — `javara_platform_administrators`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `account_id` | `UUID` | PK; FK to `javara_user_accounts.account_id`, ON DELETE CASCADE |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `REVOKED` |
| `granted_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `granted_by` | `UUID` | NULL allowed; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |

Index: `idx_platform_administrators_status` on `status`.

### V6 — `javara_permissions`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `permission_key` | `VARCHAR(160)` | PK |
| `description` | `VARCHAR(500)` | NOT NULL |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `DISABLED` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

### V7 — `javara_tenant_roles`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `role_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `tenant_id` | `UUID` | NOT NULL; FK to `javara_tenants.tenant_id`, ON DELETE CASCADE |
| `role_key` | `VARCHAR(64)` | NOT NULL |
| `name` | `VARCHAR(120)` | NOT NULL |
| `description` | `VARCHAR(500)` | NULL allowed |
| `status` | `VARCHAR(16)` | NOT NULL; defaults to `ACTIVE`; CHECK in `ACTIVE`, `DISABLED`, `DELETED` |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `updated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

Unique constraints: `uq_tenant_roles_tenant_role_key` on `(tenant_id, role_key)` and
`uq_tenant_roles_tenant_role_id` on `(tenant_id, role_id)`. Index:
`idx_tenant_roles_tenant_status` on `(tenant_id, status)`.

### V8 — `javara_tenant_role_permissions`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `role_id` | `UUID` | NOT NULL; part of composite PK; FK to `javara_tenant_roles.role_id`, ON DELETE CASCADE |
| `permission_key` | `VARCHAR(160)` | NOT NULL; part of composite PK; FK to `javara_permissions.permission_key`, ON DELETE RESTRICT |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

Composite primary key: `(role_id, permission_key)`. Index:
`idx_tenant_role_permissions_permission` on `permission_key`.

### V9 — `javara_membership_role_assignments`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `account_id` | `UUID` | NOT NULL; part of composite PK |
| `tenant_id` | `UUID` | NOT NULL; part of composite PK |
| `role_id` | `UUID` | NOT NULL; part of composite PK |
| `assigned_by` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |
| `assigned_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |

Composite primary key: `(account_id, tenant_id, role_id)`. Composite FK
`(account_id, tenant_id)` references tenant membership, ON DELETE CASCADE. Composite FK
`(tenant_id, role_id)` references the tenant-scoped role, ON DELETE CASCADE. Index:
`idx_membership_role_assignments_role` on `(tenant_id, role_id)`.

### V10 — `javara_tenant_invitations`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `invitation_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `tenant_id` | `UUID` | NOT NULL; FK to `javara_tenants.tenant_id`, ON DELETE CASCADE |
| `role_id` | `UUID` | NOT NULL; part of composite FK to tenant role, ON DELETE RESTRICT |
| `invited_by` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |
| `invited_email` | `VARCHAR(320)` | NOT NULL |
| `token_hash` | `CHAR(64)` | NOT NULL; UNIQUE |
| `expires_at` | `TIMESTAMPTZ` | NOT NULL |
| `accepted_at` | `TIMESTAMPTZ` | NULL allowed |
| `revoked_at` | `TIMESTAMPTZ` | NULL allowed |

The composite FK `(tenant_id, role_id)` references `javara_tenant_roles(tenant_id, role_id)`.
The CHECK prevents both `accepted_at` and `revoked_at` from being set at once. Index:
`idx_tenant_invitations_pending` on `(tenant_id, invited_email, expires_at)` where both
terminal timestamps are null.

### V11 — `javara_external_identities`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `external_identity_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `issuer` | `VARCHAR(1024)` | NOT NULL; trimmed length must be greater than zero |
| `subject` | `VARCHAR(512)` | NOT NULL; trimmed length must be greater than zero |
| `account_id` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE CASCADE |
| `tenant_id` | `UUID` | NULL allowed; FK to `javara_tenants.tenant_id`, ON DELETE CASCADE |
| `linked_by` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |
| `linked_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `revoked_at` | `TIMESTAMPTZ` | NULL allowed |

Partial unique index `uq_external_identities_global_active` enforces active-link
uniqueness globally on `(issuer, subject)` where
`tenant_id IS NULL AND revoked_at IS NULL`. Partial unique index
`uq_external_identities_tenant_active` enforces it within a tenant on
`(issuer, subject, tenant_id)` where `tenant_id IS NOT NULL AND revoked_at IS NULL`.
Index: `idx_external_identities_account_scope` on `(account_id, tenant_id)`.

### V12 — `javara_auth_sessions`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `session_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `account_id` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE CASCADE |
| `authenticated_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `last_activity_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `expires_at` | `TIMESTAMPTZ` | NOT NULL; must be later than `authenticated_at` |
| `revoked_at` | `TIMESTAMPTZ` | NULL allowed |
| `authentication_context` | `TEXT` | NOT NULL |

CHECK constraint: `last_activity_at >= authenticated_at`. Indexes:
`idx_auth_sessions_account` on `(account_id, authenticated_at DESC)` and
`idx_auth_sessions_active_expiry` on `expires_at` where `revoked_at IS NULL`.

### V13 — `javara_refresh_credentials`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `credential_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `session_id` | `UUID` | NOT NULL; FK to `javara_auth_sessions.session_id`, ON DELETE CASCADE |
| `token_hash` | `VARCHAR(255)` | NOT NULL; UNIQUE |
| `created_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `expires_at` | `TIMESTAMPTZ` | NOT NULL; must be later than `created_at` |
| `revoked_at` | `TIMESTAMPTZ` | NULL allowed |

Indexes: `idx_refresh_credentials_session` on `session_id` and
`idx_refresh_credentials_active_expiry` on `expires_at` where `revoked_at IS NULL`.

### V14 — `javara_platform_activity_events`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `event_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `actor_account_id` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |
| `action` | `VARCHAR(160)` | NOT NULL |
| `target_type` | `VARCHAR(160)` | NOT NULL |
| `target_id` | `VARCHAR(255)` | NOT NULL |
| `occurred_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `metadata` | `JSONB` | NULL allowed |

Indexes: `idx_platform_activity_events_occurred` on `(occurred_at DESC, event_id DESC)` and
`idx_platform_activity_events_actor` on `(actor_account_id, occurred_at DESC)`.

### V15 — `javara_tenant_activity_events`

| Column | Type | Nullability / default |
| :--- | :--- | :--- |
| `event_id` | `UUID` | PK; defaults to `gen_random_uuid()` |
| `tenant_id` | `UUID` | NOT NULL; FK to `javara_tenants.tenant_id`, ON DELETE RESTRICT |
| `actor_account_id` | `UUID` | NOT NULL; FK to `javara_user_accounts.account_id`, ON DELETE RESTRICT |
| `action` | `VARCHAR(160)` | NOT NULL |
| `target_type` | `VARCHAR(160)` | NOT NULL |
| `target_id` | `VARCHAR(255)` | NOT NULL |
| `occurred_at` | `TIMESTAMPTZ` | NOT NULL; defaults to `CURRENT_TIMESTAMP` |
| `metadata` | `JSONB` | NULL allowed |

Indexes: `idx_tenant_activity_events_tenant_occurred` on
`(tenant_id, occurred_at DESC, event_id DESC)` and
`idx_tenant_activity_events_actor` on `(actor_account_id, occurred_at DESC)`.
