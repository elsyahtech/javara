# Draft: JAVARA Child API CONNECTED

> **Status: DEFERRED.** CONNECTED is not supported by the current installer or
> runtime. Until the implementation and readiness gates below are complete,
> `make install` supports `SSO=true` or `SSO=false` as STANDALONE only. It must
> not offer a partially configured CONNECTED mode.

## Purpose and scope

CONNECTED is the non-SSO Child API profile for an application that participates
in the JAVARA ecosystem. The Child API runs business logic locally while
delegating token trust and authorization data to a JAVARA SSO Provider.

This is an instance capability, independent of the local tenancy choice
`SINGLE`/`SHARED`. `Public API (No Auth)` describes endpoint policy, not another
instance mode.

## Decisions already locked

- Disable local core IAM/SSO capabilities: no local sign-in, account/tenant/
  role/permission management endpoints, Bootstrap Admin, token issuance, or
  local JWKS.
- Validate JAVARA-issued tokens against a trusted remote issuer/JWKS. Never
  fall back to a local issuer or keys if remote validation is unavailable.
- Resolve each protected request's tenant context against the active central
  tenant context. Any tenant identity in the request or accepted token is
  validated; it cannot select or authorize a tenant by itself. This behavior
  is independent of the Child API's local `SINGLE`/`SHARED` setting.
- Read authorization data from the central JAVARA ecosystem; the Child API
  does not write central account, tenant, role, or permission data. Do not
  require a duplicate JAVARA tenant record in the local business database.
- Keep local PostgreSQL/Redis for business data and local cache. Use separate
  connections and credentials for central authorization PostgreSQL/Redis.
- Fail closed when token, tenant, membership, permission, or authorization
  consistency cannot be established. Do not silently downgrade to STANDALONE.
- Until CONNECTED is supported, the installer must not offer it. With
  `SSO=false`, the installer selects STANDALONE without asking for central
  issuer/JWKS or central database/cache settings. Once CONNECTED is supported,
  it becomes the default operation mode for `SSO=false`.

## Target request flow

1. Validate the token signature and claims against the configured trusted
   issuer and JWKS, including the expected issuer, audience, expiry, and key ID.
2. Resolve and validate the central tenant context for each protected request.
   In `SHARED`, the tenant selector is required according to the endpoint
   contract; in `SINGLE`, the local tenant mode remains independent and must
   not bypass central validation.
3. Check account/session status, active membership, and exact permission using
   central authorization state.
4. Execute business logic using local business data and the validated request
   context. The central tenant ID may be stored locally as an opaque identifier;
   no cross-database foreign key or mandatory tenant mirror is assumed.
5. Deny protected requests if any required validation or authoritative
   authorization result is unavailable or inconsistent.

The modular boundary is decided, but the transport and query contract for
central authorization remains configurable/open. Do not infer that the Child
API directly queries either central database until that access pattern is
selected and reviewed.

## Modular configuration contract

Use typed, grouped configuration with safe defaults, validation, and deployment
overrides. Keep issuer trust, central PostgreSQL/Redis clients, tenant
resolution, and authorization reads behind separate configuration groups and
interfaces. Do not hard-code deployment endpoints, credentials, or policy
values. Missing or invalid required CONNECTED settings must fail startup or
readiness; they must never trigger local SSO/authorization fallback.

The configuration structure and extension points are decided. During
implementation, document the concrete property names, default values, valid
ranges, override sources, and unset/invalid behavior:

| Area | Required decision |
| :--- | :--- |
| Issuer/JWKS trust | Safe trust defaults; property names, issuer/JWKS URL formats, trust/allowlist rules, key refresh/cache behavior, and discovery support. |
| Central PostgreSQL | Separate connection group; URL/host, database, user, TLS, secret source, pool limits, timeouts, and health/readiness defaults. |
| Central Redis | Separate connection group; endpoint, authentication/TLS, secret source, key namespace, timeout, cache read behavior, and bounded retry/backoff/TTL defaults. |
| Tenant validation | Pluggable authoritative lookup; accepted identifiers, request/header/token mapping, and behavior for missing, inactive, or unknown tenants. |
| Authorization reads | Read-only interface for account/session, membership, role, permission, and revocation state; the authoritative source is explicitly configured. |
| Consistency/failure | Configurable stale/inconsistency detection and safe behavior. Default to fail-closed; use authoritative PostgreSQL re-check only when it can establish current state. |
| Installer/runtime lifecycle | Mode-specific prompts/config, startup validation, readiness/degraded defaults, deployment overrides, and operator mode-change procedure. |

Use the central authorization system as the source of truth. Do not expose
secrets in logs, generated reports, or error responses. Do not provide
success-shaped fallback behavior for invalid or missing central configuration.

## Readiness and test gate

CONNECTED must remain unavailable until all applicable items are complete:

- Configuration and secret handling are finalized for trusted issuer/JWKS and
  separate central PostgreSQL/Redis connections.
- Runtime wiring cannot accidentally use local SSO, local issuer keys, or local
  authorization data as a fallback.
- Tenant and authorization validation contracts are documented and fail
  closed on unavailable, unknown, inactive, or inconsistent state.
- Installer tests prove SSO-disabled installs select STANDALONE before this
  gate, and only offer CONNECTED after the feature is implemented and validated.
- Integration tests cover valid/invalid tokens, JWKS unavailability and key
  rotation, central connection failures, tenant mismatch/inactive tenant,
  revoked session, missing membership/permission, cache staleness, and
  cross-tenant isolation.
- Operational checks cover connection health, secret redaction, timeouts,
  readiness behavior, and recovery after central services become available.

Until these gates pass, use STANDALONE for an SSO-disabled installation. Its
separate restrictions remain: no central IAM/JWKS requirement and only
explicitly public endpoints are supported.
