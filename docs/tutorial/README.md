# JAVARA Tutorials

These tutorials are hands-on workflows. Each one lists prerequisites, the
settings or commands to use, and the result to check. Some tutorials require a
separate local installation or an external service. The
[functional and operational assessment](../assessments/functional-operational-testing.md)
tracks which workflows have recorded test evidence; tutorial instructions by
themselves are not proof that a workflow has been tested.
For a code-based index linking features to all relevant documentation, tests,
and evidence, see the [Feature catalog](../FEATURE-CATALOG.md).

## Start here

1. [From a clean clone to your first authenticated request](first-api-workflow.md):
   install local services, sign in as ADMIN, create a USER, and call a
   protected endpoint.
2. [Create your first shared tenant](first-tenant-workflow.md): use a separate
   `SHARED` installation, accept a tenant invitation, and call a tenant API.

## Account and access tutorials

- [Register and recover an account](account-lifecycle.md): verify email,
  request password recovery, and understand duplicate-registration responses.
- [Enroll email OTP MFA](mfa-email-otp.md): enroll a second factor and complete
  an MFA login.
- [Enroll and use a passkey](webauthn-passkeys.md): configure browser origins,
  enroll a WebAuthn credential, and sign in with it.
- [Test suspicious-login step-up](suspicious-authentication.md): trigger a
  local risk signal and complete email verification.
- [Upgrade stored password hashes](password-hash-upgrade.md): migrate a test
  account from BCrypt to Argon2 after a successful login.
- [Refresh and revoke a session](session-management.md): rotate refresh
  tokens and verify logout.
- [Create and assign a role](roles-and-permissions.md): grant and revoke a
  permission using the role APIs.
- [Use cookie authentication in a browser](browser-cookie-authentication.md):
  configure CORS, cookies, and CSRF protection.

## Integration tutorials

- [Accept external IdP tokens](external-idp.md): configure a trusted issuer
  and bootstrap a linked administrator.
- [Use identity-management APIs without local login](identity-management.md):
  keep user administration while disabling built-in login.
- [Issue a service-client token](service-clients.md): create an OAuth client
  and request a client-credentials token.
- [Connect a child API to JAVARA JWTs](child-api-jwt.md): publish JWKS and
  configure a downstream API.

## Configuration and operations tutorials

- [Disable bootstrap administrator creation](initial-admin.md): keep the
  created ADMIN account and remove its bootstrap password from configuration.
- [Select runtime modules](runtime-module-selection.md): compare built-in and
  external-auth module profiles.
- [Set application name and timezone](application-identity.md): update local
  application identity settings.
- [Observe an authentication rate limit](rate-limits.md): trigger and inspect
  a local `429` response.
- [Connect an existing PostgreSQL database](database-connection.md): set the
  connection and apply migrations.
- [Apply a development schema migration and seed](database-migrations.md): add
  the products example to a disposable database, run its sample seed, and
  verify both.
- [Configure and run a database backup](database-backups.md): create a
  scheduled backup and test one immediately.
- [Configure forwarded headers from a trusted proxy](reverse-proxy.md): enable
  proxy handling only behind a trusted, network-isolated proxy.
- [Enable local HTTPS](tls-https.md): configure a test PKCS12 keystore.
- [Require inbound client certificates](inbound-mtls.md): enable mTLS with a
  trusted client certificate.
- [Configure password-policy datasets](password-policy-datasets.md): replace
  local samples with approved datasets.

All examples use local demonstration accounts. Do not copy sample passwords
or tokens into a real deployment.
