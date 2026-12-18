# JAVARA Single Sign-On Architecture

<p align="center">
  <img src="./javara-single-sign-on-architecture.png" alt="JAVARA single sign-on logical flow" width="700" />
</p>

## Overview

At the high level, JAVARA Central Authentication provides shared sign-in for connected
JAVARA websites and APIs. Its technical instance is named JAVARA Authentication. Users
authenticate through this service and receive a JAVARA-standard JWT that connected
applications can consume.

The external IdP validates the user's credentials when external sign-in is configured.
JAVARA then resolves the external identity to a local account and issues its own JWT; the
external IdP token or response is not the token used by Child APIs.
The sequence below shows the external IdP branch. Local JAVARA credential sign-in uses the
same local-account resolution and JAVARA JWT issuance without the IdP redirect.

## Instance SSO capability mode

`make install` asks whether the instance enables JAVARA SSO (default `true`) and
stores the choice in local configuration as `app.security.sso.enabled`. If disabled,
the installer asks for one of two operation modes, stored as
`app.security.sso.operation-mode`. This capability is independent of the
`SINGLE`/`SHARED` tenancy mode.

- When enabled, the instance exposes its local authentication/token-issuing and
  account, tenancy, role, and permission management capabilities behind their
  respective security guards. Core IAM/SSO endpoints and beans are enabled.
  Business APIs may also run on the same instance.
- When disabled with `CONNECTED`, the instance does not expose local login or
  account/tenancy/role/permission management endpoints or beans, issue local
  tokens, or serve its own JWKS.
  It acts as a Child API/resource server and validates tokens against a trusted
  JAVARA SSO issuer/JWKS while reading central authorization data through
  PostgreSQL and Redis connections in the JAVARA ecosystem. The Child API is
  read-only with respect to central account, tenancy, role, and permission data;
  its business data remains local. The installer
  requests the remote issuer/JWKS and both central data-source configurations.
  The instance continues to use its locally provisioned PostgreSQL/Redis for
  its own   business data and cache; central IAM connections are separate.
  Tenant context and any tenant identity carried by a request/token are
  validated against the active central tenant context. A duplicate local JAVARA
  tenant record is not required.   This is the target default operation mode when local SSO is disabled and
  CONNECTED is supported. CONNECTED runtime/installer support is deferred;
  meanwhile, `make install` supports `SSO=false` only as STANDALONE and does not
  offer CONNECTED. Protected endpoints fail closed if token, tenant, or
  authorization cannot be verified.
- When disabled with `STANDALONE`, the instance has no central JAVARA SSO/IAM
  integration and does not require central JWKS or IAM synchronization at
  installation/startup. Only endpoints explicitly declared public are
  supported; protected endpoints are not supported in this mode, and
  non-public/unmatched routes are denied. Network/deployment controls may
  restrict service reachability but do not constitute endpoint authorization.
  Core IAM/SSO endpoints and beans, including JWKS integration, are disabled;
  business logic uses the local database without connecting to the central
  JAVARA SSO/IAM ecosystem.
  A full JAVARA tenant or central tenant context is not required; application-
  local tenant context is optional when business logic needs it.

Neither SSO-disabled mode falls back to local JAVARA token issuance. CONNECTED
uses grouped, typed configuration with safe defaults and deployment overrides
for remote issuer/JWKS trust and separate central PostgreSQL/Redis connections.
Concrete property names and environment-specific values are finalized with the
runtime contract; credentials and deployment endpoints are never hard-coded.
CONNECTED resolves tenant context from
the central source on every request, independently of local `SINGLE`/`SHARED`
configuration. The central tenant ID is stored as an opaque value in the local
business database; no cross-database foreign key or local tenant mirror is
required.

Local sign-in resolves accounts using the `GLOBAL`/`TENANT_LOCAL` contract above and
verifies only `LOCAL` accounts whose status is `ACTIVE` and which are not deleted.
Email lookup is case-insensitive; passwords are verified exactly as supplied against
their stored one-way hash. Missing accounts, invalid passwords, external-only accounts,
and inactive/deleted accounts receive the same generic authentication failure. Apply
rate limiting/throttling by account and source IP without permanent account lockout;
security logs must not contain passwords or tokens.

This sequence diagram describes a **logical authentication flow**, not a required
deployment topology. JAVARA Central Authentication names a responsibility and does not
necessarily run as a separate application or process. Its deployed technical instance is
JAVARA Authentication. For example, a database-specific starter may provide authentication
as a built-in API in the same application. Check the selected branch's documentation for
its actual implementation and deployment model.

Initial installation selects `SINGLE` or `SHARED` mode. After migrations, first-run
application bootstrap in `SINGLE` mode creates one internal tenant with a stable generated
key, then gives the Bootstrap Admin an active membership and Tenant Administrator role in
that tenant. The Bootstrap Admin also retains its platform-root authority. Tenant-scoped
API requests resolve the sole tenant automatically and reject a client-supplied
`X-Tenant-Key`. In `SHARED` mode, first-run bootstrap creates no tenant; the Bootstrap
Admin creates tenants and assigns their initial Tenant Administrators through platform
administration. `X-Tenant-Key` is required only on tenant-scoped protected API requests;
platform-wide and public endpoints do not require it. A missing required header returns
400 `TENANT_CONTEXT_REQUIRED`; an unknown key or inactive tenant returns a generic 404
`TENANT_NOT_FOUND`, with no fallback. The header selects the logical tenant context in
the shared JAVARA database; it does not replace the JWT or grant access.

The initial JAVARA JWT contract includes:

- `sub`: stable JAVARA user account identity.
- `iss`: JAVARA Authentication, the token issuer.
- `aud`: exactly the intended Child API recipient; JAVARA issues it only when the
  requested audience is in its configured allowlist. The allowlist is configuration,
  not an implied database registry of Child APIs.
- `iat` and `exp`: token issue time and expiry.

Child APIs pin the expected issuer and their own accepted audience in local
configuration. They accept only RS256 and validate the signature, `kid`, issuer,
audience, and expiration. Allow at most 60 seconds of clock skew, cache JWKS, and
refresh keys when a token has an unknown `kid`. If validation cannot be completed,
reject the request; do not fall back to unverified claims. During key rotation, publish
old and new public keys concurrently for at least the maximum access-token lifetime plus
the clock-skew allowance.

Tenant-local account lookup needs a tenant hint before authentication: in `SHARED`, the
login request supplies `tenant_key`; in `SINGLE`, the sole tenant is implicit. This hint
only scopes identity lookup and does not authenticate the user, grant membership, or set
authorized tenant context. Global accounts are resolved by globally unique email without
a tenant hint. On every protected request, tenant context is resolved again (`X-Tenant-Key`
in `SHARED`, the sole tenant in `SINGLE`) and membership/roles/permissions are validated;
they are not trusted as login hints or required JWT claims. The current JWT contract does
not include a tenant claim. If a request or accepted token does carry tenant identity, it
must match the active, authorized tenant context; it cannot select or authorize a tenant
by itself. In CONNECTED mode, resolve that context against the central JAVARA tenant
source.
Each Child API validates `aud` against its configured accepted audience; a database
registry of Child APIs is not implied by this token contract.

Because this service protects access to many applications, it is a critical
part of JAVARA. JAVARA uses OWASP ASVS Level 3 as a security reference for this
high-impact capability.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Client as JAVARA Website or Client
    participant IdP as External Identity Provider
    participant JAVARA as JAVARA Central Authentication
    participant Child as Child API
    participant Store as Shared JAVARA PostgreSQL / Redis

    User->>Client: Start sign-in
    Client->>JAVARA: Request authentication
    JAVARA-->>User: Redirect to external IdP
    User->>IdP: Authenticate
    IdP-->>User: Return authentication response
    User->>JAVARA: Submit response to JAVARA callback
    JAVARA->>IdP: Validate/exchange authentication response
    IdP-->>JAVARA: Verified external identity
    JAVARA->>JAVARA: Resolve external identity to local account
    JAVARA-->>Client: Issue JAVARA-signed access token

    Client->>Child: Call API with JAVARA JWT and X-Tenant-Key (in SHARED mode)
    Child->>JAVARA: Obtain or refresh JAVARA public signing keys
    JAVARA-->>Child: Publish signing keys (JWKS)
    Child->>Child: Validate JWT and resolve X-Tenant-Key
    Child->>Store: Read membership and role/permission data
    Store-->>Child: Return authorization data
    Child->>Child: Map capability to permission and authorize
    Child-->>Client: Return authorized response
```

The external IdP authenticates the user, but JAVARA issues the token used for
authentication across the JAVARA platform. A Child API validates the JWT and checks the
account status. In `SHARED` mode, the request's `X-Tenant-Key` selects the tenant context.
An active Bootstrap Admin has platform-level authority, but that status alone does not
grant implicit access to tenant mutations. In `SINGLE`, the account also has active
membership and the Tenant Administrator role in the sole tenant. In `SHARED`,
platform-level authority does not imply membership in each tenant; tenant users need
active membership and permission for the selected tenant.

In `SHARED`, Bootstrap Admin has platform scope only. Platform support access to a
tenant requires an explicit entitlement scoped to `platform_admin` and
`target_tenant`; active platform-admin status alone is not sufficient. A separate
platform administrator with grant/revoke authority manages entitlements, without
self-grant; Bootstrap Admin delegates that authority to selected platform admins.
Grant/revoke changes are audited. Entitlements remain active until revoked, and revocation immediately
invalidates active break-glass sessions for that pair. An entitled admin must still
explicitly activate break-glass with the target `tenant_id`, short justification,
valid ticket/incident reference, and re-authentication. Do not enable break-glass
until the ticket/incident validation method is decided. Each JIT session expires
automatically within 60 minutes. Context selection and every mutation must be
recorded transactionally in the audit log. Break-glass does not bypass system-role
protections or the minimum `TENANT_ADMIN` permissions.

In `SINGLE`, first-run bootstrap gives the Bootstrap Admin an active membership and
`TENANT_ADMIN` role in the sole tenant; the Bootstrap Admin uses that membership for
normal tenant operations and does not need break-glass to enter that tenant.

For an incident, Bootstrap Admin may disable a user account globally. Tenant Admin
may disable only a membership in the tenant they administer. Global account deactivation revokes all sessions and refresh credentials and
invalidates authorization caches. PostgreSQL must confirm the data change,
session/token revocation, audit record, and outbox event in one transaction;
Redis must acknowledge eviction of authorization and active-session/refresh
token cache entries. Child APIs do not provide synchronous per-instance
acknowledgements. Use a bounded synchronous Redis retry with staged short
backoff (initial default may be three attempts, configurable per deployment);
if it still fails, do not report success and retain
`PENDING`/`RETRY` in the outbox for background retry. Keep the account disabled
and fail closed for protected requests while state is unconfirmed. Cache TTL
must be moderate, not permanent, and configurable. Child API defaults to
fail-closed; an authoritative re-check may be used only when it can establish
current state. Retry/backoff/TTL values and consistency signals have safe
defaults but remain tunable per deployment.

Account reactivation uses a one-time link with a 15-minute TTL sent to the
previously verified email address. The user must verify the email and set a new
password different from the one used before the incident. Do not create a fully
active session until the password change succeeds. MFA is deferred to a later
phase; ticket-reference verification remains deferred separately.

The Child API reads authorization data from the shared database or Redis cache, with
PostgreSQL authoritative.

When a JAVARA API itself acts as a Child API, it consumes the same JAVARA JWT and applies
the same centralized authorization rules. All tenant data remains in the shared JAVARA
database; no separate database per tenant or Child API is implied.

