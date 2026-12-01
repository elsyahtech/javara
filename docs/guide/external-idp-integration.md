# External IdP integration

## Provider setup and authorization

With `auth-api` disabled, JAVARA does not provide its own login, MFA, password
recovery, or token issuance endpoints. With `resource-server` enabled and
`external-idp.enabled: false`, it continues to accept only JAVARA-compatible
tokens. To validate access tokens from Keycloak, Entra ID, Auth0, or another
OIDC provider, enable the external IdP integration and configure each trusted
issuer explicitly:

```yaml
app:
  features:
    auth-api: false
    resource-server: true
    identity-management: true
    rate-limiting: false
  security:
    service-auth:
      enabled: false
    jwt:
      transport: BEARER
    external-idp:
      enabled: true
      providers:
        - id: company-idp
          issuer-uri: https://identity.example.com/tenant
          # Optional. If omitted, JAVARA uses OIDC issuer discovery.
          jwk-set-uri: https://identity.example.com/tenant/keys
          audiences:
            - javara-api
          authorization-mode: JAVARA_ROLES
          provisioning-mode: INVITATION
          email-claim: email
          email-verified-claim: email_verified
```

External IdP mode requires `app.security.jwt.transport: BEARER`; startup rejects
`COOKIE` (including the default transport) rather than silently ignoring
external user Bearer tokens. The cookie transport is designed for JAVARA's own
access cookies and service Bearer tokens, not external user JWTs.

`issuer-uri` must exactly match the JWT `iss` claim. Provider and JWKS URLs
must use HTTPS; HTTP is accepted only for localhost development. The optional
`jwk-set-uri` may be omitted when the issuer exposes standard OIDC discovery.
The decoder verifies the signature, issuer, expiry, subject, and at least one
configured audience; configured JWKS decoding currently accepts RS256. The
unverified issuer is used only to select a decoder from the configured
allowlist, and the selected decoder still validates the signed issuer and
token. Keep the provider list narrow and do not accept arbitrary issuer URLs
or unverified tokens.

The external identity key is the verified pair `(iss, sub)`, never the email
address. JAVARA stores an explicit link from that pair to a local user and
requires an active tenant membership before granting access. Email is only
used for an administrator-directed invitation or account-linking workflow.
There is no automatic just-in-time account creation or email-based account
linking.

Authorization defaults to `JAVARA_ROLES`: role assignments and permissions
remain in JAVARA's database and are evaluated in the selected tenant. To use
IdP role claims instead, configure `authorization-mode: CLAIMS`,
`authorities-claim`, and explicit `authority-mappings`; unmapped claim values
grant nothing. Claim mapping does not bypass the required identity link or
active local tenant membership. `CLAIMS` is supported only in `SINGLE` tenancy.
With `SHARED` tenancy, startup rejects this mode so an IdP claim cannot carry
the same mapped privilege across tenant contexts. Use `JAVARA_ROLES` in shared
deployments; JAVARA resolves those authorities from the active tenant's
membership and permission records on each request.

Provisioning is a separate choice:

- `provisioning-mode: ADMIN` lets an authorized JAVARA administrator create
  or link a specific `(issuer, subject)` through the external identity
  administration API. Existing accounts are linked only by explicit local
  user ID; email matching never links accounts automatically.
- `provisioning-mode: INVITATION` sends a single-use invitation bound to the
  configured issuer. Acceptance requires a valid token from that issuer with
  a matching email and `email_verified: true`. Invitations expire after 24
  hours. In SHARED mode, `make tenant-setup` uses this mode to invite the first
  tenant administrator.

In SHARED mode, linking or revoking an identity for a `GLOBAL` account requires
a platform administrator. `users:manage` is tenant-scoped and is not sufficient
to change the authentication source shared by that account across tenants.

For a SINGLE installation, an optional explicit bootstrap identity can create
the first external administrator on the existing `default` tenant:

```yaml
app:
  security:
    external-idp:
      bootstrap-admin:
        enabled: true
        issuer-uri: https://identity.example.com/tenant
        subject: "<exact-sub-claim-from-the-IdP>"
        email: administrator@example.com
        tenant-key: default
        platform-administrator: false
```

Bootstrap is tied to the configured issuer and subject, fails rather than
linking an existing user by email, and is idempotent for that exact identity.
For SHARED mode, create the first tenant using `make tenant-setup` and the
issuer's invitation provisioning mode. A bootstrap identity can also be
configured for an already-existing active tenant by setting its tenant key.
After bootstrap succeeds, disable it. Protect these settings as deployment
configuration; never use email as the identity key.

JAVARA validates the external JWT and applies local tenant membership and
authorization; the identity provider remains responsible for user
authentication, its MFA policy, and its own account recovery. JAVARA's local
Email OTP and WebAuthn MFA settings apply only to the built-in authentication
API and are not an MFA guarantee for externally authenticated users. Use the
identity provider's MFA and recovery policies for those accounts.

The `identity-management` module provides explicit external identity
provisioning, linking, revocation, invitations, and local role administration.
Revoking an identity link blocks its subsequent authentication. If the last
link is revoked, the active account remains `EXTERNAL` with no sign-in method;
its local password is not restored. A tenant administrator can send an
identity recovery invitation, using an `INVITATION`-mode provider, to an
active `EXTERNAL` member with no active identity link. The user must first
regain access to the configured IdP and accept the single-use invitation with
a verified-email token. Recovery adds only an identity link and preserves the
account's membership and roles. In SHARED mode, recovery for a `GLOBAL`
account requires a platform administrator.
SCIM provisioning and automatic JIT provisioning are not included.
See [External IdP operations](api-usage.md#external-identity-provider) for the
available routes and acceptance flow.
