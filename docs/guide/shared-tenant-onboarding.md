# Shared-Mode Tenant Onboarding

This guide walks through the complete first-tenant setup in `SHARED` mode,
from local configuration through the first tenant-scoped login. It also
explains how the bootstrap platform administrator differs from a tenant
administrator.

## Flow at a glance

<img src="./shared-tenant-onboarding.png" alt="Shared Tenant Onboarding Flow">

## 1. Configure the installation

Create or update the runtime configuration:

```bash
make setup
```

For `SHARED` mode:

- Enable the built-in authentication API and resource-server token validation.
- Disable service-to-service authentication. Service-client credentials are
  not tenant-scoped.
- Configure SMTP so tenant invitations can be sent.
- Enter the bootstrap platform administrator's email and password.

Check the setup summary and make sure it reports `service-auth=false`. The
configuration is stored locally in `config/application.yml`; do not share that
file because it contains credentials and signing keys. `make security-setup`
can be run separately if you want to configure session and suspicious-login
policies.

`make setup` only writes local configuration. It does not create the PostgreSQL
database, apply migrations, or create the bootstrap user. Make sure the
configured database exists and is the intended JAVARA database before
continuing.

Creating a fresh database does not update `config/application.yml`. If the
runtime configuration is already present, verify its tenancy mode and
service-auth setting rather than assuming it was reset with the database.

## 2. Create the first tenant

Run this once for each tenant that does not already exist:

```bash
make tenant-setup
```

This command starts JAVARA. On this startup Flyway applies pending migrations
and JAVARA creates the configured bootstrap platform administrator if needed;
then the tenant-setup command runs interactively and asks for:

1. A unique tenant key, such as `acme` (lowercase letters, digits, `_`, and
   `-` are allowed).
2. A display name, such as `Acme Corporation`.
3. An identity model (`GLOBAL` by default).
4. A registration policy (`ADMIN_INVITE` by default).
5. The initial tenant administrator's email address.

It creates the tenant, assigns the initial invitation the `TENANT_ADMIN` role,
and emails a single-use invitation. Record the tenant key printed in the
success output. The tenant key is different from the display name and tenant
UUID.

**Do not rerun `make tenant-setup` to add another member.** It always attempts
to create a new tenant. If the key already exists, the command returns
`Tenant key already exists`; use the invitation API in
[Add another member](#7-add-another-member-to-an-existing-tenant) instead.

## 3. Choose whose email receives the first invitation

The bootstrap platform role and the tenant-administrator role are separate
scopes, but the same account can hold both:

| Email entered during tenant setup | Result after accepting |
|---|---|
| Same as the bootstrap administrator | The existing bootstrap account becomes a member of this tenant with `TENANT_ADMIN`. Accept using its existing password. No second invitation is needed. |
| Different and not registered yet | A new global account is created and added as `TENANT_ADMIN`. The bootstrap administrator remains a platform administrator but is not a member of this tenant. |
| Different but already registered | The existing account is added to this tenant. Accept using that account's current password; an invitation does not reset passwords. |

With the default `GLOBAL` identity model, an email identifies one account across
the installation. An account can belong to multiple tenants through
memberships. `TENANT_LOCAL` is a different identity model and should be chosen
when tenant-local accounts are required; changing the identity model after
memberships or invitations exist requires an explicit data migration.

The bootstrap administrator is not automatically a tenant member in
`SHARED` mode. If the first invitation goes to another address, that bootstrap
account cannot log in to the tenant until it is invited and accepts.

## 4. Start the API and accept the invitation

`make tenant-setup` shuts down its temporary application after provisioning
the tenant and sending the email. Start the API in a terminal and leave it
running before calling the acceptance endpoint:

```bash
make run
```

If `make run` is already running, keep using that instance.

Use the exact endpoint and send the token and password as JSON:

```http
POST http://localhost:8080/api/v1/auth/invitations/accept
Content-Type: application/json

{
  "token": "<single-use-token-from-email>",
  "password": "<existing-account-password-or-new-password>"
}
```

The text in angle brackets is a placeholder: replace it with the actual value
locally and remove the brackets. Do **not** send `X-Tenant-Key` on invitation
acceptance; the token identifies the tenant. For an existing account, use its
current password. For a new account, choose a password that meets the
configured password policy.

The token is single-use and expires after seven days. Treat it as a secret:
never paste it into chat, tickets, screenshots, or logs.

## 5. Log in

After accepting the invitation, log in with the invited account. In `SHARED`
mode, login itself requires the tenant key as an HTTP header:

```http
POST http://localhost:8080/api/v1/auth/login
X-Tenant-Key: <tenant_key>
Content-Type: application/json

{
  "email": "<invited-account-email>",
  "password": "<account-password>"
}
```

Use the `tenant_key` printed by `make tenant-setup` or returned as
`data.tenantKey` by invitation acceptance. Do not use the display name, UUID,
or invitation token. For example, if the response contains
`"tenantKey": "acme"`, send `X-Tenant-Key: acme`.

For a protected tenant API request in `BEARER` token mode, send both headers:

```http
GET http://localhost:8080/api/v1/auth/sessions
X-Tenant-Key: <tenant_key>
Authorization: Bearer <access-token>
```

The tenant key selects the tenant; the access token authenticates the user.
Keep access and refresh tokens in a secure client or secret store, and never
share them in troubleshooting messages.

## 6. Tenant administrator versus platform administrator

`TENANT_ADMIN` manages members and role assignments within its tenant. It does
not grant `platform:roles:manage`. Therefore, `GET /api/v1/roles` returns
`403 Access is denied` for a tenant administrator; that endpoint manages the
global role catalog.

Tenant administrators can use tenant-scoped operations such as:

- `POST /api/v1/admin/tenant/invitations` to invite members.
- `GET /api/v1/users/{userId}/roles` and
  `PUT /api/v1/users/{userId}/roles` to inspect or assign tenant roles.
- `GET /api/v1/admin/tenant/membership-audit` to review membership changes.

These requests require the tenant key and an access token with the appropriate
tenant permission. The platform administrator configured in `make setup` keeps
its platform authority, but it must also be a member of the selected tenant
before it can log in under that tenant.

## 7. Add another member to an existing tenant

Use an active tenant administrator's access token to invite another user. Do
not rerun `make tenant-setup`.

```http
POST http://localhost:8080/api/v1/admin/tenant/invitations
X-Tenant-Key: <tenant_key>
Authorization: Bearer <tenant-admin-access-token>
Content-Type: application/json

{
  "email": "<invitee-email>",
  "roleKey": "USER"
}
```

This example gives the invitee the standard `USER` role. Use
`TENANT_ADMIN` only when the invitee should administer this tenant. If adding
the bootstrap administrator, use the exact email configured by `make setup`.
The existing account accepts with its current password; after acceptance, log
in with the tenant key. Because the account remains a platform administrator,
it can then access platform role-catalog endpoints as well as its tenant
permissions.

## 8. Verify tenant isolation (optional)

For a local isolation check, create a second tenant with a different tenant
key using `make tenant-setup`. Accept its initial administrator invitation
while the API is running, then invite a separate `USER` account to that tenant.
Use tenant-specific administrator accounts that are not platform
administrators so platform privileges do not affect the result.

Call `GET /api/v1/users` with each tenant's own `X-Tenant-Key` and
administrator access token. Each response should list only that tenant's
members. Then try a tenant-scoped operation with the other tenant's key; it
should be denied rather than expose or change the other tenant's data. An
account that is not a member of a tenant should not be able to log in using
that tenant's key.

## External IdP setup (alternative)

For a deployment where Keycloak, Entra ID, Auth0, or another OIDC provider
owns user authentication, configure external IdP mode instead of enabling
JAVARA's built-in `auth-api`. The current `make setup` wizard does not yet
collect external provider details; edit the ignored
`config/application.yml` locally and keep the provider configuration and SMTP
credentials out of Git.

Use the following module and provider settings. Replace the sample issuer,
JWKS URI, and audience with values from the actual provider. `jwk-set-uri` may
be omitted when the issuer supports OIDC discovery.

```yaml
app:
  tenancy:
    mode: SHARED
  features:
    auth-api: false
    resource-server: true
    identity-management: true
    rate-limiting: false
  email:
    enabled: true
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
          jwk-set-uri: https://identity.example.com/tenant/keys
          audiences:
            - javara-api
          authorization-mode: JAVARA_ROLES
          provisioning-mode: INVITATION
          email-claim: email
          email-verified-claim: email_verified
```

Configure `spring.mail` host, port, username, and password in the same local
configuration (or supply them through environment variables). External
invitations need email delivery. Do not configure JAVARA's local bootstrap
password or local MFA as a substitute for the IdP's administrator and MFA
policies. The external provider must issue a signed access token whose exact
`iss` matches `issuer-uri`, whose audience includes `javara-api`, and whose
verified identity is represented by `(iss, sub)`.

Then run `make tenant-setup`. The command runs Flyway migrations, asks for the
tenant details and initial administrator email, shows configured
`INVITATION` providers, and emails a `TENANT_ADMIN` invitation. The
administrator signs in with the provider and accepts it with the external
access token at `POST /api/v1/external/invitations/accept`; no tenant header is
required on acceptance. Use the returned `tenantKey` for subsequent requests.
If the email already belongs to a JAVARA account, setup will not link it by
email. The initial command creates an invitation for a new identity; to add an
existing account, use an authorized tenant administrator's regular external
invitation API and set that account's `targetUserId` explicitly.

After acceptance, JAVARA validates the external token and checks the linked
identity, tenant membership, and local roles on protected requests. Local
login, local password recovery, and JAVARA MFA endpoints are unavailable in
this mode; configure sign-in, MFA, and account recovery at the IdP. External
JAVARA role administration and invitation endpoints remain available through
the `identity-management` module.

## Common errors

| Error or symptom | Meaning and next step |
|---|---|
| `Tenant key already exists` from `make tenant-setup` | The tenant already exists; this command did not add or invite a member. Use the invitation API above. |
| `X-Tenant-Key is required for API requests` | In `SHARED` mode, add the tenant key header to login and tenant API requests. Invitation acceptance is the exception. |
| `Invalid tenant key` | Use the lowercase `tenant_key`, not its display name, UUID, or invitation token. |
| `Invalid email or password` for the bootstrap account | The bootstrap account may not be a member of the selected tenant. Invite that account to the tenant and accept using its existing password. |
| `403 Access is denied` from `GET /api/v1/roles` | Expected for `TENANT_ADMIN`; the global role catalog requires platform authority. |
| `make run` rejects `SHARED` because service authentication is enabled | Set `app.security.service-auth.enabled: false` in `config/application.yml`. Recreating the database does not rewrite this local config. |
| External mode fails at startup | Check that `auth-api=false`, `resource-server=true`, `identity-management=true`, and `service-auth=false`; provider issuer and audience configuration must also be valid. |
| External invitation acceptance returns `400` | Check invitation expiry, issuer match, subject, matching email, and a Boolean `email_verified: true` claim in the provider token. |

For more setup and runtime issues, see the
[Troubleshooting guide](troubleshooting.md).
