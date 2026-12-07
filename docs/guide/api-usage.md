# API and Access Rules

The API base path is `/api/v1`. The root `GET /` endpoint is a simple
availability response; it is not a full health or readiness check.
In `SHARED` mode, API requests require `X-Tenant-Key`; it selects the tenant
context but does not grant membership or permissions. Login requires an active
membership in the selected tenant, and protected API permissions are resolved
within that tenant. Refresh maintains the global account session but does not
grant tenant access. Invitation acceptance is the exception: the single-use
token determines its tenant.

## Authentication

### JAVARA-issued tokens

When JAVARA is the central issuer, use its built-in login flow for user tokens
or the service client-credentials flow for backend services. Child APIs
validate signatures using `/.well-known/jwks.json` and enforce the configured
issuer, audience, and scopes. See the
[cross-service JWT integration guide](jwt-integration.md) for the claim
contract, key rotation, and current limitations.

### External identity provider

When `app.security.external-idp.enabled=true`, obtain an access token from the
configured identity provider; JAVARA does not expose its built-in login,
refresh, logout, password-recovery, or MFA endpoints in this mode. Send the
provider's signed access token as a bearer token. In `SHARED` mode, include
the tenant key as a separate header:

```http
GET /api/v1/users
X-Tenant-Key: <tenant-key>
Authorization: Bearer <external-access-token>
```

JAVARA validates the configured issuer, signature, expiry, subject, and
audience, then resolves the exact `(iss, sub)` identity link and active tenant
membership. The token email is not used to select or link an account.
`@PreAuthorize` checks the resulting JAVARA authorities; the identity provider
performs sign-in and supplies the external token.

An administrator with `users:manage` can use one of the configured
provisioning workflows. In `ADMIN` mode, explicitly provision a new external
identity:

```http
POST /api/v1/external-identities/provision
X-Tenant-Key: <tenant-key>
Authorization: Bearer <linked-administrator-access-token>
Content-Type: application/json

{
  "issuerUri": "https://identity.example.com/tenant",
  "subject": "<exact-sub-claim>",
  "email": "user@example.com",
  "roleKeys": ["USER"]
}
```

To link an existing JAVARA account, use its local user ID rather than matching
by email:

```http
POST /api/v1/external-identities/link
X-Tenant-Key: <tenant-key>
Authorization: Bearer <linked-administrator-access-token>
Content-Type: application/json

{
  "userId": "<local-user-uuid>",
  "issuerUri": "https://identity.example.com/tenant",
  "subject": "<exact-sub-claim>"
}
```

Provisioning and linking require an `ADMIN`-mode provider. Assigning a role
other than `USER` additionally requires `roles:assign`. The external identity
must be the exact issuer and subject from a signed token. Linking changes that
account to external authentication; its local password is removed.
In `SHARED` mode, linking a `GLOBAL` account requires a platform administrator;
the account's authentication source is shared across its tenant memberships,
so `users:manage` in one tenant is not sufficient. Revoking a link for a
`GLOBAL` account has the same platform-administrator requirement.

For `INVITATION` mode, invite a new address or explicitly target an existing
local account:

```http
POST /api/v1/external/invitations
X-Tenant-Key: <tenant-key>
Authorization: Bearer <linked-administrator-access-token>
Content-Type: application/json

{
  "email": "user@example.com",
  "issuerUri": "https://identity.example.com/tenant",
  "roleKey": "USER",
  "targetUserId": "<optional-local-user-uuid>"
}
```

The recipient completes sign-in with that issuer and sends the single-use
invitation token together with an access token from the same provider:

```http
POST /api/v1/external/invitations/accept
Authorization: Bearer <external-access-token>
Content-Type: application/json

{"token": "<single-use-invitation-token>"}
```

Do not send `X-Tenant-Key` on acceptance; the invitation identifies the
tenant. The token must have the configured issuer, subject, matching email,
and a Boolean `email_verified: true` claim. If the invitation targets an
existing account, the account must be named explicitly by `targetUserId`;
acceptance never links by email alone. The invitation expires after 24 hours.

To revoke a link, use
`DELETE /api/v1/external-identities/{identityId}` with an authorized linked
administrator token and the tenant header. The external user's subsequent
requests are denied. Relinking is an explicit administrative recovery action;
retrieve the `identityId` from the administrator-only link listing:

```http
GET /api/v1/external-identities?userId=<local-user-uuid>
X-Tenant-Key: <tenant-key>
Authorization: Bearer <linked-administrator-access-token>
```

The listing contains configured provider and link status but does not expose
the raw IdP subject. After an identity is revoked, its historical link remains
available for audit and the same `(iss, sub)` can be linked again only through
an explicit authorized provisioning, link, or invitation workflow.

If the last active identity is revoked, the JAVARA account remains active and
`EXTERNAL`, but no identity can authenticate it. Its local password remains
`NULL`; JAVARA does not restore an old password or enable local sign-in.
For an active external account that still has an active membership, an
administrator with `users:manage` can send an identity recovery invitation
through an `INVITATION`-mode provider:

```http
POST /api/v1/external/invitations/recovery
X-Tenant-Key: <tenant-key>
Authorization: Bearer <linked-administrator-access-token>
Content-Type: application/json

{
  "userId": "<local-user-uuid>",
  "issuerUri": "https://identity.example.com/tenant"
}
```

The endpoint emails a single-use token; it does not return the token in the
API response. The recipient must sign in to that IdP and accept it with a
verified-email Bearer token using `POST /api/v1/external/invitations/accept`.
Acceptance adds an external identity only: the account, membership, and roles
stay unchanged, and no local password is created or restored. Recovery is
rejected while any active identity remains or if the account is inactive or
has no active membership. In `SHARED` mode, recovering a `GLOBAL` identity
requires a platform administrator. If the IdP account itself is unavailable,
restore access with the IdP first. JAVARA does not provide external IdP
password or MFA recovery; configure those policies at the identity provider.

In `SHARED` mode, configure at least one `INVITATION`-mode provider and SMTP,
then run `make tenant-setup` to create the first tenant and invite its initial
`TENANT_ADMIN`. See [shared tenant onboarding](shared-tenant-onboarding.md)
and [external IdP configuration](external-idp-integration.md) for the
complete setup and trust requirements.

In `BEARER` mode, sign in at `POST /api/v1/auth/login`. If MFA is not required
for the account, the response contains `data.accessToken` and
`data.refreshToken`. When MFA is enabled for the account, login instead returns
`202 Accepted` with `data.mfaChallenge`; no token or cookie is issued until
the challenge is completed. Send the resulting access token on protected
requests:

```http
Authorization: Bearer <access-token>
```

Public registration creates an active `USER`, never an ADMIN. In `SINGLE`
mode it follows the configured verification flow. In `SHARED` mode it is
available only when that tenant uses `SELF_SERVICE_VERIFIED`; the default
`ADMIN_INVITE` policy disables it. It returns the same generic `202 Accepted`
response whether the address is new or already registered; the response does
not return a user record or disclose account existence. When the email is
already registered, JAVARA sends an actionable notice to that mailbox; if
registration is still awaiting verification, the notice explains how to
continue without invalidating the existing link. Repeated email notifications
are throttled per address. New public registrations must verify their email
before they can sign in. See the
[email and verification guide](email-and-verification.md#public-registration-and-duplicate-email-addresses)
for details. The bootstrap administrator is created from configuration, but
in `SHARED` mode is not automatically a tenant member. Do not expose bootstrap
credentials to clients.

In shared-mode setup, `make tenant-setup` creates the tenant and emails an
invitation to the initial tenant administrator. To use the bootstrap account
within that tenant, select the same email address and accept the invitation
using that account's existing password. This makes the bootstrap account a
member of the tenant; do not send it a second invitation. Tenant
administrators with `users:manage` can invite members using
`POST /api/v1/admin/tenant/invitations`. The invitee accepts using
`POST /api/v1/auth/invitations/accept` with the single-use invitation token and
a password. An existing account must provide its current password; an
invitation token alone never resets an account password.

Inviting a different, previously unused address is also valid: accepting that
invitation creates a separate global account and grants it the tenant role
specified by the invitation. It does not change or add tenant membership to
the bootstrap administrator. Under the default `GLOBAL` identity model, an
email address can belong to only one account across the installation. If the
invited address already has an account, accept with that account's current
password.

Invitation acceptance is the exception to the shared-mode tenant-header
requirement: do not send `X-Tenant-Key` on this request. The invitation token
selects the tenant and belongs in the JSON request body, not in a header:
the API must be running (`make run`) when you submit the request. The
`make tenant-setup` command shuts down after provisioning the tenant and
sending its invitation.

```http
POST /api/v1/auth/invitations/accept
Content-Type: application/json

{
  "token": "<paste-the-token-value-from-your-email-here>",
  "password": "<current-password-or-new-password>"
}
```

The angle-bracketed text is a placeholder, not a literal value. Replace it
with the complete token from the email, without the angle brackets or extra
spaces.

For other tenant API requests after acceptance, send `X-Tenant-Key` with the
`tenantKey` printed by `make tenant-setup` or returned by invitation
acceptance. Use the `tenant_key` value, not the tenant's display name, UUID, or
invitation token. Tenant keys must be lowercase and may contain letters,
numbers, `_`, or `-`.

Login in `SHARED` mode also requires this header. Use the `tenantKey` from the
invitation-acceptance response as the header value—not `tenantId`, the email,
or the invitation token. For example, if the response contains
`"tenantKey": "unique"`, configure the login request as:

```http
POST /api/v1/auth/login
X-Tenant-Key: unique
Content-Type: application/json

{
  "email": "<invited-account-email>",
  "password": "<account-password>"
}
```

In an API client such as Postman, enter `X-Tenant-Key` in the **Headers** tab.
Keep only `email` and `password` in the JSON body.

After a successful `BEARER` login, protected tenant API requests need both the
tenant selector and the access token:

```http
GET <protected-tenant-endpoint>
X-Tenant-Key: <tenant-key>
Authorization: Bearer <access-token>
```

In the example above, `<tenant-key>` is the tenant's `tenantKey` (for this
setup, `unique`); `<access-token>` is `data.accessToken` from the login
response. These are HTTP headers, not fields in the request JSON body.

Refresh-token rotation is enabled by default and can be selected in
`make security-setup`. When enabled, every successful refresh returns a new
refresh token; save it and discard the old one. When rotation is disabled,
refresh returns the same refresh token and issues only a new access token.
User access tokens are bound to a backend-validated session. Logout, password
changes, account disablement, and account deletion revoke that session or the
user's sessions, so an already-issued access token is rejected on its next
protected request.

Logout uses the refresh token to identify the session; the access token is not
required. Use the newest refresh token when possible. A previously rotated
refresh token that JAVARA still has on record also logs out its associated
session, so logout remains effective if a client retained an older token.
Logout is idempotent: repeating it for that session does not restore the
session or its tokens.

The default session policy allows five concurrent sessions per user, rejects a
new login at that limit, expires sessions after 15 minutes without activity,
and sets a maximum session duration of 12 hours from sign-in. Idle expiry and
the maximum session duration can each be configured with `make security-setup`.
The maximum session duration is enabled by default; if disabled, the configured
refresh-token TTL becomes the fixed maximum session lifetime measured from
sign-in. Token rotation does not move this end time. The YAML setting for this
option is `absolute-lifetime-enabled`. Session policy is currently global;
per-tenant tightening is not available until tenant policy support is designed
and implemented. Older access tokens without a session identifier are rejected
after the session-lifecycle migration, so clients must authenticate again.
Successful authenticated requests and refreshes update the server-recorded
last-activity time. This measures request activity, not keyboard or mouse
activity, so background polling or refreshes can keep a session active while
the user is away. Refresh-token TTL is only an upper bound: refresh tokens
cannot outlive their session and are rejected when the session expires from
inactivity, even if the configured refresh-token TTL is 30 days.

### What happens when a token expires?

An access token is the short-lived credential sent with API requests. A
refresh token can replace expired tokens only while its server-side session
remains valid; it does not restart an expired or revoked session.

This separation is intentional: short-lived access tokens limit how long a
stolen access token can be used, while refresh tokens let an active user
continue without entering their password for every new access token. The
server-side session adds separate inactivity and maximum-lifetime limits and
lets JAVARA revoke access before a JWT's own expiry. So an expired access token
does not automatically mean the user has to sign in again.

| Situation | What to expect | What to do |
|---|---|---|
| The access token expires, but the session and refresh token are still valid | A protected request may return `401`; refresh issues a new access token and either a new refresh token (rotation on) or the same refresh token (rotation off). | In `COOKIE` mode, the browser adapter refreshes and retries the request once. In `BEARER` mode, call `POST /api/v1/auth/refresh`; save the returned refresh token only when rotation is enabled, then retry the original request once. |
| The enabled idle timeout is reached | Refresh returns `401` (`Refresh token is invalid or expired`). | Sign in again. By default, the idle timeout is 15 minutes; a successful authenticated request or refresh restarts this idle timer. If refresh was already rejected after the timeout, that session was revoked; changing the setting later cannot restore it. |
| The absolute session lifetime or refresh-token TTL is reached | Refresh returns `401`, even if the user was active recently. | Sign in again. Refreshing does not extend the session's absolute end time; that lifetime is capped at 12 hours. |
| The session was logged out, revoked, or invalidated by a security change | Existing access and refresh tokens cannot continue that session. | Sign in again if the account is still allowed to sign in. |
| The user already has the configured maximum number of active sessions | A new login returns `409`; JAVARA does not automatically evict another session. | Terminate an existing session, then sign in again. The default limit is five sessions per user. |

Example with the default 15-minute access-token lifetime: if idle expiry is
disabled and a user waits more than 15 minutes, a protected request using the
old access token can still return `401` because that access token expired.
Refreshing with the current refresh token can succeed; use the new access
token for the next protected request. The result of the refresh—not the first
`401` alone—shows whether the session can continue.

The `401` responses described above are normal authentication outcomes, not
proof that JAVARA has crashed. If refresh itself returns `401`, stop retrying
with that token and ask the user to sign in again. A `5xx` response or a
network error is a different problem and should be handled as a service or
connectivity failure.

For `BEARER` mode, send the latest refresh token in the request body:

```http
POST /api/v1/auth/refresh
Content-Type: application/json

{"refreshToken":"<latest-refresh-token>"}
```

With rotation enabled, every successful refresh rotates the refresh token.
Never retry with the old token after a successful refresh: reusing a
rotated/revoked token is treated as possible token theft and revokes that
user's active sessions. With rotation disabled, the refresh token remains
unchanged and replay detection is unavailable; protect it from theft and rely
on its fixed expiry and session revocation. In `COOKIE` mode, the browser sends
the HttpOnly refresh cookie; see the
[cookie authentication tutorial](../tutorial/browser-cookie-authentication.md).
When rotation is enabled, custom clients should allow only one refresh request
at a time per session; two simultaneous refreshes using the same token can
look like token reuse. The
optional [browser adapter](../../sdk/browser/README.md) coordinates concurrent
refreshes for browser requests.

Users can list their active sessions with `GET /api/v1/auth/sessions`. The
session termination endpoints require the user's current password; terminating
all sessions also invalidates the session used to make the request.
Session termination endpoints are limited to five requests per 15 minutes per
server-resolved client address by default (the direct network peer). Behind a
reverse proxy, requests share the proxy's address unless forwarded-header
handling is explicitly enabled. Run `make server-setup` to enable it; this
configures Spring to honor forwarded headers but does not verify the proxy
identity or enforce a trusted-proxy allowlist. Enable it only when the
application port is private to the proxy and the proxy removes client-supplied
forwarding headers and writes canonical values. See the
[proxy configuration guide](network-security.md#reverse-proxies-and-client-ips).
The policy is configurable under
`app.middleware.rate-limit.session-reauth`.

For browser cookies and CSRF, see the
[cookie authentication tutorial](../tutorial/browser-cookie-authentication.md).

## Endpoint overview

| Method and path | Access | Notes |
|---|---|---|
| `GET /` | Public | Simple welcome response |
| `POST /api/v1/auth/register` | Public | Creates an active, unverified USER when eligible; always returns the same generic `202`; sends verification or duplicate-address guidance to the submitted mailbox |
| `POST /api/v1/admin/tenant/invitations` | Tenant `users:manage` | Emails a single-use invitation for an assignable tenant-scoped role |
| `POST /api/v1/auth/invitations/accept` | Public; invitation token and password required | Accepts an invitation, creates or joins the account, and adds its tenant membership |
| `DELETE /api/v1/admin/tenant/members/{userId}` | Tenant `users:manage` | Suspends only the selected tenant membership |
| `POST /api/v1/admin/tenant/members/{userId}/reactivate` | Tenant `users:manage` | Reactivates a suspended tenant membership |
| `GET /api/v1/admin/tenant/membership-audit` | Tenant `users:manage` | Reads paginated membership suspension/reactivation events |
| `GET /api/v1/admin/platform/role-audit` | Platform administrator | Reads global role-catalog changes, separately from tenant assignment audit |
| `GET /api/v1/auth/email/verify?token=...` | Public | Displays a confirmation form; does not consume the token |
| `POST /api/v1/auth/email/verify` | Public | Consumes a single-use verification token |
| `POST /api/v1/auth/email/verification/resend` | Public | Requests another registration verification email |
| `POST /api/v1/auth/password/reset/request` | Public | User requests a password-reset link; response is generic to prevent account enumeration |
| `GET /api/v1/auth/password/reset?token=...` | Public | Displays a password-reset form; does not consume the token |
| `POST /api/v1/auth/password/reset` | Public | Accepts a URL-encoded one-time token and new password |
| `POST /api/v1/auth/email/change` | Authenticated USER or ADMIN | Requires the current password; confirms the new address before changing it |
| `POST /api/v1/admin/users/{userId}/email/change` | ADMIN | Requires the administrator's current password and confirmation of the new address |
| `POST /api/v1/admin/users/{userId}/security/force-password-reset` | ADMIN | Emergency action: replaces the password with an undisclosed random secret, revokes sessions, locks sign-in, and emails an admin-authored notice |
| `POST /api/v1/admin/users/{userId}/password/recovery/authorize` | ADMIN | After out-of-band support verification, sends a one-time link for the user to choose a password |
| `POST /api/v1/admin/users/{userId}/security/mfa/force-reset` | `mfa-recovery:manage` | After out-of-band support verification, resets MFA factors, revokes sessions, and requires reenrollment |
| `POST /api/v1/admin/users/{userId}/security/mfa/recovery/authorize` | `mfa-recovery:manage` | After out-of-band support verification, emails a single-use MFA reset link to the verified address |
| `GET /api/v1/auth/mfa/recovery?token=...` | Public one-time token | Displays the recovery confirmation form without consuming the token |
| `POST /api/v1/auth/mfa/recovery` | Public one-time token | Consumes the confirmation and resets MFA factors |
| `POST /api/v1/auth/login` | Public | Returns tokens or an MFA challenge; unverified accounts receive the generic invalid-credentials response |
| `POST /api/v1/auth/mfa/login/otp/verify` | Public MFA challenge | Verifies a one-time code from a configured provider; issues tokens only after successful verification |
| `POST /api/v1/auth/mfa/login/passkey/verify` | Public MFA challenge | Verifies a WebAuthn assertion; issues tokens only after successful verification |
| `POST /api/v1/auth/mfa/login/passkey/enroll` | Public required-enrollment challenge | Completes required passkey enrollment before issuing tokens |
| `GET /api/v1/auth/mfa` | USER or ADMIN | Returns deployment policy, enrolled methods, and preferred method |
| `POST /api/v1/auth/mfa/email/enroll` | USER or ADMIN | Requires the current password and sends an email OTP |
| `POST /api/v1/auth/mfa/email/enroll/verify` | USER or ADMIN | Verifies the enrollment OTP; enabling the factor revokes active sessions |
| `POST /api/v1/auth/mfa/passkeys/enroll/options` | USER or ADMIN | Requires the current password and returns WebAuthn creation options |
| `POST /api/v1/auth/mfa/passkeys/enroll` | USER or ADMIN | Completes passkey enrollment; enabling the factor revokes active sessions |
| `POST /api/v1/auth/mfa/preference` | USER or ADMIN | Selects an enrolled, deployment-allowed preferred factor; requires current password |
| `POST /api/v1/auth/mfa/disable` | USER or ADMIN | Disables an enrolled factor; requires current password |
| `POST /api/v1/auth/refresh` | Public | Issues a new access token; rotates the refresh token when rotation is enabled |
| `POST /api/v1/auth/logout` | Refresh token for the session | Revokes that session and its access tokens; cookie mode also requires a CSRF token |
| `POST /api/v1/auth/password/change` | USER or ADMIN | Requires current password; revokes all sessions and requires signing in again |
| `GET /api/v1/auth/sessions` | Authenticated USER | Lists the user's active sessions |
| `POST /api/v1/auth/sessions/{sessionId}/terminate` | Same USER | Requires current password; terminates the selected session |
| `POST /api/v1/auth/sessions/terminate-all` | Same USER | Requires current password; terminates all sessions |
| `POST /api/v1/admin/users/{userId}/sessions/terminate` | ADMIN | Requires the administrator's current password; terminates the target user's sessions |
| `GET /api/v1/admin/role-audit?page=0&size=20` | `roles:assign` or `platform:roles:manage` | Reads paginated role definition and assignment audit events |
| `GET /api/v1/admin/platform/role-audit?page=0&size=20` | Platform administrator | Reads global role-catalog audit events |
| `GET /api/v1/auth/csrf` | Public in cookie mode | Gets a CSRF token; not found in Bearer mode |
| `GET /api/v1/users?page=0&size=20` | `users:read` permission | Lists users; built-in ADMIN has this permission by default; available with `auth-api` or `identity-management` |
| `POST /api/v1/users` | `users:manage` | Creates a USER when `auth-api` is enabled; built-in ADMIN has this permission by default |
| `GET /api/v1/users/{id}` | Same user or `users:read` | Gets a user; available with `auth-api` or `identity-management` |
| `GET /api/v1/users/findUserByIdWithSelectedColumns/{id}` | Same user or `users:manage` | Gets selected fields; requires `auth-api` |
| `PUT /api/v1/users/{id}` | Same user or `users:manage` | Changes active status only; omit the `email` field entirely; password is not accepted |
| `DELETE /api/v1/users/{id}` | Same user or `users:manage` | Soft-deletes the account and revokes its sessions; requires `auth-api` |
| `GET /api/v1/users/{userId}/roles` | Same user or `users:read` | Reads the user's assigned roles |
| `PUT /api/v1/users/{userId}/roles` | `roles:assign` permission | Replaces role assignments in the selected tenant |
| `GET /api/v1/roles` | `platform:roles:manage` authority | Lists built-in and custom role definitions |
| `GET /api/v1/roles/permissions` | `platform:roles:manage` authority | Lists assignable permission keys |
| `POST /api/v1/roles` | `platform:roles:manage` authority | Creates a custom role |
| `PUT /api/v1/roles/{key}` | `platform:roles:manage` authority | Updates a custom role |
| `DELETE /api/v1/roles/{key}` | `platform:roles:manage` authority | Deletes an unassigned custom role; returns HTTP `200` with the standard success envelope and `data: null` |

`PUT /api/v1/users/{id}` updates the active status. Send only the `isActive`
field:

```json
{
  "isActive": false
}
```

Do not include `email` in this request, even if it is unchanged or set to
`null`. To change another user's email as an administrator, use
`POST /api/v1/admin/users/{userId}/email/change`; to change your own email, use
`POST /api/v1/auth/email/change`. Both flows require confirmation of the new
address. Password changes use their dedicated endpoints.

“Same user” means the authenticated account ID must match the `{id}` or
`{userId}` in the path. This gives a regular authenticated user self-service
access to their own user record and role list; it does not let them list users
or manage another account. The self-service `PUT` can deactivate the user's
own account, which revokes its sessions; `DELETE` soft-deletes the user's own
account and also revokes its sessions. Use these actions carefully. Email and
password changes have dedicated endpoints with re-authentication/verification
requirements.

### Expected access and session outcomes

With the built-in permissions, the usual outcomes for a baseline `USER` and
`ADMIN` are:

| Authenticated account | `GET /api/v1/users` | `GET /api/v1/users/{id}` |
|---|---|---|
| Baseline `USER` without `users:read` | `403 Access is denied` | `200` for its own account; `403 Access is denied` for another user's account |
| Built-in `ADMIN` with `users:read` | `200` with a paginated user list | `200` for users it is authorized to read |

`POST /api/v1/users` requires `users:manage`; the built-in `ADMIN` has this
permission by default. A successful `POST /api/v1/auth/logout` revokes the
session. Reusing that session's access token on a protected endpoint then
returns `401 Authentication is required`; this differs from `403`, which
means the session is authenticated but lacks permission for that operation.

Authorization checks permissions, not hardcoded role names. The built-in
ADMIN role receives management permissions by default, but a custom database
role can also receive catalogued permissions. The code defines which
permission protects each endpoint; creating a role cannot invent new
endpoint capabilities.

When `auth-api=false` and `identity-management=true`, `GET /api/v1/users` and
`GET /api/v1/users/{id}` remain available for tenant-scoped user discovery and
administration. They require an authenticated principal and the same
`users:read` permission as in built-in authentication mode. Without an accepted
Bearer token, these routes return `401 Authentication is required`; a
validly authenticated caller without permission receives `403 Access is
denied`. `resource-server=true` validates tokens but does not issue them.
Enabling `identity-management` adds user-query routes; it does not add a login
endpoint or issue user tokens. When `external-idp.enabled=false`, the resource
server accepts only JAVARA-compatible tokens. Configure a trusted external
issuer to use its tokens; see the
[External IdP integration guide](external-idp-integration.md).

In this mode, built-in authentication routes such as login, registration, and
email change are not registered and return `404 Not Found`. The
identity-management-only user controller provides read endpoints, not
`POST /api/v1/users` account creation. A create request without a token may
first receive `401` from the security filter; this does not mean that the
identity-management-only mode supports creating users through that route.
Use the configured external identity provider and JAVARA's invitation,
membership, role, and external-identity management endpoints for onboarding.
Other identity-provider integrations must provide their own provisioning and
linking workflow. If both `auth-api` and `identity-management` are disabled,
the user routes are not registered.

Role definitions, assignments, and permissions are stored in PostgreSQL and
resolved from the database for each authenticated request. Redis caches the
effective authorization snapshot using tenant and revision-specific keys;
PostgreSQL remains authoritative. In the current `SINGLE` tenancy mode, roles
are associated with the internal default organization. In `SHARED` mode,
tenant role assignments are scoped to the selected tenant, while the role
catalog and role definitions are platform-wide.

### Tenant administrator and platform administrator

`TENANT_ADMIN` is a tenant-scoped role. It can manage members and assign roles
within its tenant, but it does not grant `platform:roles:manage`. Therefore,
`GET /api/v1/roles` returning `403 Access is denied` for a tenant administrator
is expected; that endpoint manages the global role catalog. Tenant
administrators can inspect and assign tenant roles through
`GET /api/v1/users/{userId}/roles` and `PUT /api/v1/users/{userId}/roles`, and
review membership changes through `GET /api/v1/admin/tenant/membership-audit`.
These requests still require `X-Tenant-Key` and a Bearer access token.

The bootstrap administrator configured by `make setup` is a platform
administrator, but in `SHARED` mode it is not automatically a member of any
tenant. To use that account in a tenant, invite the same email address and
accept the invitation using its existing password. After joining the tenant,
it can sign in with that tenant's key and retain its platform role-catalog
authority.

### Create and assign a custom role

The following example uses Bearer tokens. Keep tokens in environment
variables and do not paste them into documentation, shell history, or support
messages. In cookie transport mode, send the authenticated cookies and the
required CSRF token instead.

For a local installation, set the base URL and provide these values from your
local API client:

```bash
export BASE_URL=http://localhost:8080
# Set ADMIN_TOKEN, USER_ID, and USER_ACCESS_TOKEN in your local client.
```

First, an administrator can inspect the permissions that are currently
enforced by the API:

```bash
curl -sS "$BASE_URL/api/v1/roles/permissions" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

Create a role with the existing `users:read` permission:

```bash
curl -sS -X POST "$BASE_URL/api/v1/roles" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "key": "LOCAL_ACCOUNT_READER",
    "displayName": "Local account reader",
    "description": "May read user accounts",
    "permissions": ["users:read"]
  }'
```

The endpoint returns `201 Created`. Assign it to a test user; JAVARA retains
the baseline `USER` role even when it is omitted from the request:

```bash
curl -sS -X PUT "$BASE_URL/api/v1/users/$USER_ID/roles" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"roles":["LOCAL_ACCOUNT_READER"]}'
```

The response contains both `USER` and `LOCAL_ACCOUNT_READER`. With an
already-issued access token for that user, `GET /api/v1/users` should now
return `200`. Remove the custom permission by replacing the assignments with
the baseline role, then retry with that same access token:

```bash
curl -sS -X PUT "$BASE_URL/api/v1/users/$USER_ID/roles" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"roles":["USER"]}'

curl -i "$BASE_URL/api/v1/users" \
  -H "Authorization: Bearer $USER_ACCESS_TOKEN"
```

After revocation, the final request should return `403 Forbidden`, without
refreshing or signing in again. This demonstrates that current authorization
comes from PostgreSQL and its revision-matched cache, not a role claim frozen
in the JWT. Perform this check with a disposable development user.

### Review role audit events

Users with `roles:assign` or `platform:roles:manage` can read paginated role audit events. The endpoint
records role creation, update, and deletion, assignment replacement, and
system-created initial role assignments. Use `page` (zero-based) and `size`
(1-100); results are newest first:

```bash
curl -sS "$BASE_URL/api/v1/admin/role-audit?page=0&size=20" \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

Each event includes `eventType`, `actorType`, `actorUserId`, `targetUserId`,
`roleKey`, `beforeState`, `afterState`, and `occurredAt`. Initial assignments
use `actorType: "SYSTEM"` with a null `actorUserId`; changes requested by an
authenticated user include that user's ID. Role snapshots and assignment
snapshots are structured JSON; a missing before/after state is `null`.
Pagination metadata (`page`, `size`, `totalElements`, `totalPages`, `hasNext`,
and `hasPrevious`) is returned alongside `data`.

The application only exposes event creation as part of the role/assignment
transactions and provides no update or delete API for audit records. No
automatic retention or purge policy is configured; database retention and
backup policies apply.

`401 Unauthorized` means the request did not have an accepted authenticated
session (for example, a missing, expired, or revoked token). `403 Forbidden`
means the caller authenticated but lacks the required permission. Therefore,
an ADMIN request to `GET /api/v1/users/{id}` should return `200` for an
existing user while the ADMIN token/session is valid; if it returns `401`,
check which access token or cookie the client actually sent and whether that
session is still active.

### MFA login and enrollment

The login JSON may include an optional `mfaMethod` (`EMAIL_OTP` or
`WEBAUTHN`) to select an enrolled factor allowed by deployment policy:

```json
{
  "email": "user@example.com",
  "password": "your-password",
  "mfaMethod": "EMAIL_OTP"
}
```

Without that field, JAVARA uses the account's preferred factor. A challenge
response has no access token, refresh token, or authentication cookie:

```json
{
  "httpCode": 202,
  "success": true,
  "data": {
    "mfaChallenge": {
      "challengeId": "challenge-uuid",
      "method": "EMAIL_OTP",
      "availableMethods": ["EMAIL_OTP", "WEBAUTHN"],
      "action": "VERIFY",
      "expiresAt": "2026-11-26T16:00:00Z"
    }
  }
}
```

For an OTP, submit `challengeId` and the eight-digit code to
`POST /api/v1/auth/mfa/login/otp/verify`. For a passkey, send `challengeId`
and the browser-generated assertion JSON to
`POST /api/v1/auth/mfa/login/passkey/verify`. Under required policy, a new
account first enrolls the configured default factor: complete the email code
challenge through the email verification endpoint or submit the WebAuthn
registration credential to `/api/v1/auth/mfa/login/passkey/enroll`. The API
issues tokens only after verification or enrollment succeeds.

An incorrect code on a valid OTP challenge returns the generic `401` challenge
error. The user can retry while the challenge remains valid, until
`max-attempts` is reached (five by default); failed login MFA attempts also
count toward the configured suspicious-authentication threshold. That threshold
can require step-up on the next sign-in, but does not hard-lock the account;
each challenge remains limited to its own configured attempts. A correct code
before expiry or the attempt limit completes authentication and returns tokens.
When the `PHISHING_RESISTANT` profile is active, email is not an allowed factor
or step-up fallback; risk step-up requires an enrolled WebAuthn authenticator.
If none is available, access is denied and the deployment's verified recovery
process must be used.

An authenticated user can inspect policy and enrolled factors with
`GET /api/v1/auth/mfa`. Email enrollment starts at
`POST /api/v1/auth/mfa/email/enroll` with `currentPassword`, then completes at
`POST /api/v1/auth/mfa/email/enroll/verify` with `challengeId` and `code`.
An enrollment challenge has `action: "ENROLL"` and must be completed through
the enrollment verification endpoint. `POST /api/v1/auth/mfa/login/otp/verify`
is for login challenges (`action: "VERIFY"`) and required enrollment during
login. Sending an enrollment challenge to the login endpoint returns the
generic `401` challenge error;
that purpose mismatch does not check the OTP or consume the enrollment
challenge. Submitting a wrong code to the correct enrollment endpoint does
count as a failed attempt; after the configured `max-attempts` (five by
default), the challenge is consumed and a new enrollment challenge is needed.
Passkey enrollment starts at
`POST /api/v1/auth/mfa/passkeys/enroll/options` with `currentPassword`; submit
the returned creation options and browser-generated credential to
`POST /api/v1/auth/mfa/passkeys/enroll`. Use `/mfa/preference` to choose an
enrolled allowed factor and `/mfa/disable` to remove one; both require the
current password. Enabling or changing factors revokes active sessions.
Required policy prevents disabling the last factor.

The allowed-method list is deployment-wide; there is no tenant-specific MFA
policy. SMS and WhatsApp providers and phone-number enrollment are not
implemented. Email OTP is not phishing-resistant, and MFA is not yet a
step-up control for sensitive operations.

## Request and response format

User creation expects JSON:

```json
{
  "email": "person@example.com",
  "password": "at-least-8-characters"
}
```

Passwords must be 8–72 characters. Public registration creates an active USER
whose email must be verified before login. Verification links expire after the
configured duration (24 hours by default) and can only be used once. The
resend endpoint responds with `202 Accepted` whether or not an account needs
verification. User-management `PUT` accepts `isActive` only; the `email` field
must be omitted, and including a `password` is rejected. Email changes must use
the dedicated confirmation flow. Self-service password changes require an authenticated USER or ADMIN
session and the current password:

```http
POST /api/v1/auth/password/change
Content-Type: application/json
Authorization: Bearer <access-token>
```

```json
{
  "currentPassword": "current-secret",
  "newPassword": "new-secret-at-least-8-characters"
}
```

After a successful change, all sessions are revoked, including the session
that submitted the request. Sign in again using the new password. Cookie
transport also clears the access and refresh cookies. The endpoint shares the
default re-authentication rate limit of five requests per 15 minutes per
client address.

Forgotten-password recovery is initiated by the user:

```http
POST /api/v1/auth/password/reset/request
Content-Type: application/json
```

```json
{
  "email": "person@example.com"
}
```

The response is always `202 Accepted` and does not reveal whether the address
has an account. Eligible users receive a single-use link at their verified
address. The user chooses the new password; successful completion applies the
password policy and revokes all active sessions.

For an emergency such as a suspected password compromise, an administrator can
invalidate the credential immediately. This action requires the administrator's
current password, an incident reason, and a plain-text notice for the user:

```http
POST /api/v1/admin/users/{userId}/security/force-password-reset
Content-Type: application/json
Authorization: Bearer <admin-access-token>
```

```json
{
  "currentPassword": "admin-current-secret",
  "reason": "Suspected credential compromise",
  "notificationMessage": "We detected activity that may put your account at risk. Contact support using the verified phone number on file."
}
```

JAVARA replaces the credential with a randomly generated secret that is never
shown to the administrator or user, revokes all sessions, blocks sign-in, and
sends a security notice to the user's verified address. The notice includes the
administrator-authored plain-text message, but never includes the generated
secret or a reset link. The reset-required state also prevents the user from
bypassing support by requesting a normal reset.

After support verifies the user's identity through a separate trusted channel,
an administrator records the support case reference and authorizes recovery:

```http
POST /api/v1/admin/users/{userId}/password/recovery/authorize
Content-Type: application/json
Authorization: Bearer <admin-access-token>
```

```json
{
  "currentPassword": "admin-current-secret",
  "supportCaseReference": "SUP-1234"
}
```

This sends a one-time reset link to the verified address. It does not unlock the
account by itself; the user must choose a password through the link. Links
expire after one hour. Reset-token values are stored as hashes, are never
returned by the API, and must be redacted from query-string logs and monitoring.
The password that was invalidated by the emergency reset is retained as a
one-way hash and rejected by later password changes and resets.
If a password is rejected, the reset page explains that it was invalidated for
security reasons and keeps the recovery form available so the user can enter a
different password without requesting a new link.
The reset page uses `no-store` and `no-referrer` headers; email-link scanners
only display the form and do not consume the token. Emergency actions,
support authorizations, and reset completions are audited without storing
passwords or reset-token values. If an authorization link expires or SMTP
delivery fails, support must verify the case again and issue a new authorization.
If the user's current email is unverified, the emergency lock still applies,
but no email is sent; support must restore a verified contact channel before
authorizing recovery.

MFA recovery is configured separately with `app.security.mfa.recovery-mode`
using `DISABLED` (default), `ADMIN_ASSISTED`, `EMAIL_LINK`, or `BOTH`. The
`make security-setup` wizard writes this setting to `config/security.yml`.
Each administrator request below requires `mfa-recovery:manage`, the
administrator's current password, and a support case reference. Verify the
user through a separate trusted support channel before calling either route.
The migration grants this permission to the built-in `ADMIN` role; custom
roles require an explicit assignment. These routes currently support local
accounts in `SINGLE` tenancy mode.

For direct support-assisted reset, select `ADMIN_ASSISTED` or `BOTH`:

```http
POST /api/v1/admin/users/{userId}/security/mfa/force-reset
Content-Type: application/json
Authorization: Bearer <admin-access-token>
```

```json
{
  "currentPassword": "admin-current-secret",
  "supportCaseReference": "MFA-SUP-1234"
}
```

JAVARA removes enrolled factors, outstanding MFA challenges and WebAuthn
credentials, revokes all active sessions, clears failed-authentication risk
counters, and requires MFA reenrollment at the user's next login. When email
delivery is enabled, a security notice is sent to a verified email address.

For email-link recovery, select `EMAIL_LINK` or `BOTH` and ensure email
delivery is enabled. After support verification, authorize the email:

```http
POST /api/v1/admin/users/{userId}/security/mfa/recovery/authorize
Content-Type: application/json
Authorization: Bearer <admin-access-token>
```

```json
{
  "currentPassword": "admin-current-secret",
  "supportCaseReference": "MFA-SUP-1234"
}
```

The target must be an active local account with a verified email. Authorization
revokes sessions immediately and sends a single-use link that expires after 15
minutes. Its `GET /api/v1/auth/mfa/recovery?token=...` page does not consume
the token; the user must submit the form with `POST
/api/v1/auth/mfa/recovery`. Completion resets factors and forces reenrollment
at the next login. The link proves possession of the mailbox only; support
must verify identity before authorizing it. Recovery tokens are stored as
hashes; redact the URL token from query logs and monitoring. These endpoints
do not reset the user's password, and JAVARA MFA recovery does not apply to
external-identity-provider accounts.

An incorrect current password returns `401 Unauthorized`; reusing the current
password or selecting a password in the configured common/breached-password
datasets returns `400 Bad Request`. The API uses the same generic message for
both dataset matches and never logs the submitted password.
Validation errors identify the affected field and a safe reason; rejected
values, including passwords, are not included in API responses or application
logs.

The verification `GET` only renders a confirmation form; the `POST` consumes
the token so link scanners do not verify accounts merely by following links.
The verification `POST` is exempt from CSRF because possession of its
single-use token is the proof of intent. Email-change requests leave the
current address active until the new address is confirmed; completing a change
revokes the user's active sessions. Password changes, completed email changes,
and new sessions send security notifications after the database transaction
commits.

Responses use an envelope. Successful responses contain fields such as
`httpCode`, `message`, `success`, and `data`. Errors contain `httpCode`,
`success`, and `error`, including errors raised by service-level API
exceptions. The users collection returns `200 OK` with an empty `data` array
and `totalElements: 0` when no users exist.

## Pagination

`GET /api/v1/users` returns a page containing only the selected public user
fields. It accepts:

- `page`: zero-based page index, default `0`
- `size`: page size, default `20`, allowed range `1`–`100`
- Results use `createdAt` descending and `id` ascending as a stable order.

Requests with a size outside `1`–`100` return `400 Bad Request`. Results use
a stable order so adjacent pages are less likely to repeat or skip records
when creation timestamps match. The response includes `page`, `size`,
`totalElements`, `totalPages`, `hasNext`, and `hasPrevious` alongside `data`.
An out-of-range page is still a successful empty page.

Example response:

```json
{
  "httpCode": 200,
  "message": "Users retrieved successfully",
  "success": true,
  "data": [
    {
      "id": "0c472662-aeac-4f82-b7e1-703f94c79641",
      "email": "person@example.com",
      "isActive": true,
      "createdAt": "2026-11-23T12:00:00",
      "updatedAt": null,
      "deletedAt": null
    }
  ],
  "count": 1,
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "hasNext": false,
  "hasPrevious": false
}
```

## Common status codes

| Status | Meaning |
|---|---|
| `200` | Request succeeded |
| `201` | User created |
| `400` | Invalid request, validation error, or unsupported page size |
| `401` | Missing/invalid authentication, invalid credentials, or an expired/revoked session or refresh token |
| `403` | Authenticated but not allowed to perform this action |
| `404` | Requested user/resource not found |
| `409` | Duplicate active email, concurrent update conflict, or maximum active sessions reached |
| `429` | Endpoint rate limit reached; check `Retry-After` |
| `503` | Redis rate-limit service is unavailable |

## Data behavior

- Passwords are stored as hashes; never send or log passwords outside the
  required request.
- Refresh tokens are stored in PostgreSQL as SHA-256 hashes.
- User deletion is soft deletion. The database row remains, but normal reads
  hide it and its email can be reused.
- Flyway migrations manage the schema. Do not edit an already-applied
  migration.
