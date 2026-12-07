# JAVARA Tutorials

These tutorials are hands-on workflows. Each one lists prerequisites, the
settings or commands to use, and the result to check. Some tutorials require a
separate local installation or an external service. The
[functional and operational assessment](../assessments/functional-operational-testing.md)
tracks which workflows have recorded test evidence; tutorial instructions by
themselves are not proof that a workflow has been tested.
For a code-based index linking features to all relevant documentation, tests,
and evidence, see the [Feature catalog](../FEATURE-CATALOG.md).

## Tutorial format

Tutorials follow the same reader path: **What you will do**, difficulty and
estimated time, **Before you start**, numbered steps, and the result to check.
Troubleshooting, cleanup, and next steps are included where they help the
reader complete or safely leave the exercise. Estimates assume prerequisites
are ready; email delivery and large downloads can take longer. A difficulty
label or time estimate is not evidence that a first-time JAVARA user has
completed the tutorial unaided.
Advanced tutorials also show **Additional requirements** near the difficulty
and time estimate when they need tools, services, accounts, or data beyond a
standard local JAVARA installation. These are preparation notes, not evidence
that a workflow has been tested.

## Start here

1. [First Run: install and start JAVARA locally](first-run.md): install local
   services, start the API, and check that it responds.
2. [Make your first authenticated API request](first-api-workflow.md): sign in
   as ADMIN, create a USER, and call an authenticated endpoint.
3. [Understand API access, permissions, and logout](understanding-access.md):
   see allowed access, a permission denial, and session revocation.
4. Optional: [register and verify a local account](public-registration.md)
   using SMTP and an inbox you can access.
5. [Create your first shared tenant](first-tenant-workflow.md): use a separate
   `SHARED` installation, accept a tenant invitation, and call a tenant API.

## How to follow a tutorial

If you are new to JAVARA, start with **First Run**, then continue to the first
authenticated API request. Other tutorials link back to the step they need.

For each tutorial:

1. Read its **Before you start** or **Prerequisites** section first. It tells
   you what must already exist, such as a running JAVARA server, a test
   account, or an email inbox you can open.
2. A **terminal** is the app where you type commands. Run each command in the
   folder named by the tutorial. When a tutorial says to use a second
   terminal, leave the first one open as instructed.
3. Copy only the text inside a command box. Replace example values written
   like `<YOUR_EMAIL>` with your own test value, and remove the angle
   brackets. Do not paste the brackets themselves.
4. Follow the steps in order. Check the **Expect** or **Verify** instruction
   before going to the next step. A different result means stop and use that
   tutorial's troubleshooting notes instead of guessing.
5. Keep passwords, email codes, invitation links, and access or refresh
   tokens private. Use test accounts and local data; do not paste secrets
   into chat, screenshots, or source files.

When a tutorial uses `curl`, it is a command that sends an API request and
prints JAVARA's response. The number beside `HTTP` is the response status:
`200` or another `2xx` status usually means the step worked; `401` means
sign-in is missing or expired; `403` means the signed-in account is not
allowed to do that action. If you receive `429`, stop sending requests and
wait for the rate-limit period described by the tutorial before trying again.
If a terminal asks for a password and does not show the characters as you
type, that is normal. The First API tutorial also offers an optional Postman
collection for readers who prefer a graphical API client.

Some tutorials need an email service, a browser with a passkey, or another
system. The tutorial names those requirements. A successful local example
does not automatically mean a production setup is safe or ready.
Shortened JSON examples show the response fields needed to follow a step;
dynamic values are placeholders. Treat them as illustrative response shapes,
not as local test evidence, unless the tutorial explicitly links them to a
recorded test. Tutorials are guided workflows, not exhaustive API response
catalogs: they show the expected status and fields needed to continue, plus
alternate outcomes when those outcomes change the reader's next action.

## Account and access tutorials

- [Register and recover an account](account-lifecycle.md): verify email,
  request password recovery, and understand duplicate-registration responses.
- [Enroll email OTP MFA](mfa-email-otp.md): enroll a second factor and complete
  an MFA login.
- [Configure and test MFA recovery](mfa-recovery.md): compare and exercise
  administrator-assisted and email-link recovery in a disposable local setup.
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
  with a local Keycloak test realm and bootstrap a linked administrator.
- [Use identity-management APIs without local login](identity-management.md):
  keep user administration while disabling built-in login.
- [Issue a service-client token](service-clients.md): create an OAuth client
  and request a client-credentials token.
- [Connect a child API to JAVARA JWTs](child-api-jwt.md): create a small
  Spring Boot API and configure it to validate JAVARA tokens.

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
- [Configure forwarded headers from a trusted proxy](reverse-proxy.md): run a
  local Nginx proxy and learn the production trust boundary.
- [Enable local HTTPS](tls-https.md): configure a test PKCS12 keystore.
- [Require inbound client certificates](inbound-mtls.md): enable mTLS with a
  trusted client certificate.
- [Configure password-policy datasets](password-policy-datasets.md): replace
  local samples with approved datasets.

When a tutorial needs an account, use a local demonstration account unless
it explicitly says otherwise. Do not copy sample passwords or tokens into
a real deployment.
