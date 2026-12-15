# JAVARA ERD Architecture

## Purpose and Scope

The model covers platform administration, tenant membership and authorization, account
identity, external identity links, and authentication sessions. It does not define
application-specific business data: products built on JAVARA add their own domain
entities and connect tenant-owned records to the appropriate tenant.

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
  `JAVARA_TENANTS`. `deleted_at` is nullable; email uniqueness applies to active accounts
  within their respective global or tenant-local identity scope.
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
  are unique. Audit metadata is optional.

### How to Read This Model

- **Account is an identity, not a tenant.** `javara_user_accounts` represents a person or
  principal that can authenticate. A tenant is an organization or branch context; it is
  modeled separately in `javara_tenants`.
- **Global and tenant-local identity:** A global account can have memberships in multiple
  tenants. A tenant-local account is scoped to one tenant through `identity_tenant_id`.
  The tenant's `identity_model` determines which identity model applies.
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
  permissions and membership role assignments determine their effective use.
- **Bootstrap Admin is a platform superuser.** `javara_platform_administrators` grants
  platform-level authority directly to an account; it is not a tenant role or a tenant
  membership. A Bootstrap Admin does not need to be enrolled in every tenant to hold
  platform authority, and can technically access or change data across tenants.
- **Tenant isolation has a defined limit.** Membership and tenant authorization isolate
  ordinary tenant users from one another. They do not prevent the platform superuser from
  reaching tenant data. Tenant administrators remain responsible for their tenant's
  day-to-day content and business operations.
- **Installation settings are global.** `SINGLE` or `SHARED` describes the installation,
  not an individual tenant. Redis is an optional cache and is not represented as a
  persistent entity in this ERD.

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
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_AUTH_SESSIONS : authenticates
    JAVARA_AUTH_SESSIONS ||--o{ JAVARA_REFRESH_CREDENTIALS : renews_with
```

The external IdP proves the user's identity. JAVARA resolves that identity to a local
account, evaluates tenant membership and permissions, then issues a JAVARA-signed access
token for APIs. The external identity link uses the IdP's issuer and subject; it may be
global or tenant-scoped. The IdP itself is an external system, not a JAVARA database
entity. `linked_at` records when the link was made; nullable `revoked_at` marks a
revoked link.

`JAVARA_AUTH_SESSIONS` records `authenticated_at`, `last_activity_at`, `expires_at`,
nullable `revoked_at`, and `authentication_context`. Refresh credentials record
`created_at`, `expires_at`, nullable `revoked_at`, and a unique `token_hash`. This model
assumes refresh credentials are stored as hashes and access tokens are signed tokens
rather than rows in an access-token table. Final token and session persistence rules
depend on the authentication implementation.

## Auditing Platform and Tenant Actions

The platform and tenant scopes should have distinguishable audit records. This is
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

    JAVARA_PLATFORM_AUDIT_EVENTS {
        UUID event_id PK
        UUID actor_account_id FK
        string action
        string target_type
        string target_id
        timestamp occurred_at
        json metadata
    }

    JAVARA_TENANT_AUDIT_EVENTS {
        UUID event_id PK
        UUID tenant_id FK
        UUID actor_account_id FK
        string action
        string target_type
        string target_id
        timestamp occurred_at
        json metadata
    }

    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_PLATFORM_AUDIT_EVENTS : performs
    JAVARA_USER_ACCOUNTS ||--o{ JAVARA_TENANT_AUDIT_EVENTS : performs
    JAVARA_TENANTS ||--o{ JAVARA_TENANT_AUDIT_EVENTS : scopes
```

Platform-level events should make privileged cross-tenant activity identifiable. A
tenant-scoped event records the tenant context in which the operation occurred. Audit
retention, tamper resistance, and access controls must be designed as part of the
implementation.

## Implementation Boundary

This ERD describes proposed logical entities and relationships for JAVARA. It is a
starting point for review before designing database-specific schemas, migrations, API
contracts, and authorization rules. It should not be read as a claim that the existing
PostgreSQL branch already follows this model.
