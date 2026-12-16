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
they are not trusted as login hints or required JWT claims.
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
An active Bootstrap Admin always has platform-level authority. In `SINGLE`, the account
also has active membership and the Tenant Administrator role in the sole tenant. In
`SHARED`, platform-level authority does not imply membership in each tenant; tenant users
need active membership and permission for the selected tenant. For tenant-scoped
operations, an active Bootstrap Admin bypasses tenant-level membership/role/permission
checks but must still present a valid token, have an active account, and resolve a valid
active tenant context. Record such platform-admin actions against tenants in the audit
log.
The Child API reads authorization data from the shared database or Redis cache, with
PostgreSQL authoritative.

When a JAVARA API itself acts as a Child API, it consumes the same JAVARA JWT and applies
the same centralized authorization rules. All tenant data remains in the shared JAVARA
database; no separate database per tenant or Child API is implied.

