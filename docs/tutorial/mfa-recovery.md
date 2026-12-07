# Tutorial: Configure and test MFA recovery

## What you will do

This tutorial exercises administrator-assisted reset and email-link recovery
with a disposable local account. It checks session revocation, one-time-link
behavior, and required MFA reenrollment. For mode behavior, security
requirements, and deployment limitations, read the
[MFA recovery guide](../guide/mfa.md#mfa-account-recovery) first.

**Difficulty:** Advanced | **Time:** About 30-45 minutes, plus email delivery
**Additional requirements:** A local JAVARA instance using `SINGLE` tenancy,
SMTP and an inbox you can access, a disposable verified USER account, and an
ADMIN account with `mfa-recovery:manage`.

## Before you start

- Complete the [first API tutorial](first-api-workflow.md) and use a local
  JAVARA instance with the built-in `auth-api` enabled.
- Use a **disposable local account** with an email address you can access.
  Complete email verification and enroll Email OTP using the
  [email OTP tutorial](mfa-email-otp.md). Keep the USER's email and password
  available locally.
- Make sure the latest application build includes MFA recovery and that
  database migration V18 has been applied. The built-in `ADMIN` role receives
  `mfa-recovery:manage` from that migration. If you use a custom role, grant it
  that permission explicitly.
- Keep the ADMIN's current password and a fresh ADMIN access token available
  locally. The recovery requests require both the permission and the current
  password. Sign in again after applying migration V18 or changing role
  permissions so you use a fresh token.
- Keep the disposable USER's ID from its creation response; the admin recovery
  routes address the account by ID.
- Confirm SMTP can deliver to the USER's verified inbox.
- Back up the local configuration before changing it. Do not use this
  disposable-account workflow against a shared or production deployment.
- Support must verify the USER's identity through a separate trusted channel
  before either recovery flow. The support case reference is for audit; it is
  not identity verification. An email link proves mailbox possession only.

## Tutorial flow

This diagram shows the steps in this tutorial. After each recovery, the user
signs in again and sets up MFA before JAVARA issues new tokens.

```mermaid
flowchart TD
    A[Set up test user] --> B[Admin: reset MFA]
    B --> C[End old sessions]
    C --> D[User: ENROLL]
    D --> E[Enter email code]
    E --> F[Get new tokens]
    F --> G[Admin: send link]
    G --> H[End old sessions]
    H --> I[Open email link]
    I --> J[Confirm reset]
    J --> K[Replay rejected]
    K --> L[User: ENROLL]
    L --> M[Enter email code]
    M --> N[Get new tokens]
```

## 1. Enable both recovery modes locally

Run the security setup wizard and select `BOTH` for the MFA recovery mode:

```bash
make security-setup
```

The wizard writes the setting to `config/security.yml`. Confirm it contains:

```yaml
app:
  security:
    mfa:
      recovery-mode: BOTH
```

Merge the setting into the existing configuration; do not add a duplicate
top-level `app:` section. For this local test, MFA can remain optional so you
can also manage factors normally. Preserve the rest of your existing MFA
settings:

```yaml
app:
  security:
    mfa:
      enabled: true
      required: false
      default-method: EMAIL_OTP
      allowed-methods:
        - EMAIL_OTP
        - WEBAUTHN
```

`required: false` does not bypass recovery reenrollment: after recovery,
JAVARA requires enrollment at the next login. Restart JAVARA with your usual
local command after changing configuration. Do not start a second instance
beside the one already running.

## 2. Test administrator-assisted reset

Record a test support case reference after verifying the USER through your
separate support channel. Replace the placeholders locally; do not share the
password, access token, user ID, or response secrets.

```bash
curl -i -X POST \
  http://localhost:8080/api/v1/admin/users/<USER_ID>/security/mfa/force-reset \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "currentPassword": "<ADMIN_CURRENT_PASSWORD>",
    "supportCaseReference": "MFA-TEST-ADMIN-001"
  }'
```

Expect `202 Accepted`. JAVARA removes the USER's enrolled factors and
outstanding MFA challenges, revokes active sessions, clears failed-login risk
counters, and marks the account for MFA reenrollment. If email delivery is
enabled, it also sends a security notice to the verified address.

The USER's old access token should no longer authorize requests. For example,
check the old token against the authenticated MFA status endpoint:

```bash
curl -i http://localhost:8080/api/v1/auth/mfa \
  -H "Authorization: Bearer <OLD_USER_ACCESS_TOKEN>"
```

Expect `401 Unauthorized`.

## 3. Complete the required reenrollment

Start a new login for the recovered USER:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "<USER_EMAIL>",
    "password": "<USER_PASSWORD>"
  }'
```

Expect `202 Accepted` with `data.mfaChallenge.action` set to `ENROLL` and
`data.mfaChallenge.method` set to the configured default, `EMAIL_OTP`. JAVARA
does not issue tokens before enrollment is complete. Copy the challenge ID
locally and retrieve the code from the USER's inbox.

Complete this login-enrollment challenge through
`POST /api/v1/auth/mfa/login/otp/verify`:

```bash
curl -i -X POST \
  http://localhost:8080/api/v1/auth/mfa/login/otp/verify \
  -H "Content-Type: application/json" \
  -d '{
    "challengeId": "<CHALLENGE_ID>",
    "code": "<8_DIGIT_CODE>"
  }'
```

Expect `200 OK` with newly issued tokens. Do not send this `ENROLL` challenge
to `/api/v1/auth/mfa/email/enroll/verify`; it is part of login enrollment,
not the ordinary authenticated enrollment flow. Treat the new tokens and the
email code as secrets.

## 4. Authorize email-link recovery

Verify the USER's identity again through the separate trusted support channel
and use a new support case reference. This request is also made by an ADMIN
with `mfa-recovery:manage`, using the ADMIN's current password:

```bash
curl -i -X POST \
  http://localhost:8080/api/v1/admin/users/<USER_ID>/security/mfa/recovery/authorize \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "currentPassword": "<ADMIN_CURRENT_PASSWORD>",
    "supportCaseReference": "MFA-TEST-EMAIL-001"
  }'
```

Expect `202 Accepted`, then check the USER's verified inbox for the
single-use recovery link. Authorization revokes active sessions immediately.
The link expires after 15 minutes. Its token is never returned by the admin
API; do not copy it into chat, screenshots, logs, or monitoring.

## 5. Confirm the email link and reject a replay

Open the link from the inbox in a browser. The recovery page at
`GET /api/v1/auth/mfa/recovery?token=...` should show **Confirm MFA recovery**
and a **Reset MFA factors** button. Opening or reloading this page does not
consume the link.

Click **Reset MFA factors** to submit the page's confirmation form. Expect the
success page to say that recovery is complete and the USER must sign in and
enroll an MFA method. This `POST` consumes the single-use token; submitting
the same form again should return `400 Bad Request` with an invalid-or-expired
link page.

## 6. Verify reenrollment after email-link recovery

Sign in as the recovered USER again, as in Step 3. Expect `202 Accepted` with
an `EMAIL_OTP` challenge whose action is `ENROLL`, even though the deployment
has `required: false`. Complete it with
`POST /api/v1/auth/mfa/login/otp/verify` and the code sent to the verified
inbox. Expect `200 OK` and newly issued tokens.

The tutorial is complete when both recovery paths have required a fresh
enrollment, the old sessions were rejected, and replaying the email-link
confirmation was rejected.

## If something goes wrong

- `403 Forbidden` can mean the selected recovery mode is disabled or the
  ADMIN lacks `mfa-recovery:manage`. Check `config/security.yml`, the role
  permission, and sign in again after changing permissions.
- `401 Unauthorized` from an admin recovery request can mean the supplied
  ADMIN current password is incorrect. It is checked separately from the
  bearer access token.
- If email-link authorization fails, confirm that the target is an active
  local account with a verified email, SMTP works, and no recovery is already
  pending. Do not repeatedly submit authorization requests.
- `400 Bad Request` after confirmation is expected for an expired, invalid,
  or already-used link. Verify the support case again before authorizing a new
  link.
- If login returns an MFA challenge with action `VERIFY`, stop and check that
  you are signing in as the intended recovered account. A successful recovery
  requires `ENROLL`.

## Cleanup and next steps

Restore the backed-up local configuration and restart JAVARA if you changed
settings for this exercise. Handle the disposable account using your normal
local test-data cleanup procedure. Keep audit records intact where required.

For general policy and recovery limitations, see the
[MFA guide](../guide/mfa.md). For routine factor enrollment and login, see the
[email OTP tutorial](mfa-email-otp.md). A tutorial walkthrough is not, by
itself, evidence of production readiness or complete security assurance.
