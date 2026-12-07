# Multi-factor authentication

## MFA configuration

MFA is enabled but optional by default when the built-in `auth-api` is enabled.
JAVARA currently supports email one-time codes and WebAuthn passkeys. The
deployment-wide `allowed-methods` setting limits which factors users can enroll
or select at login; there is no tenant-specific policy model. When `auth-api`
is disabled, JAVARA does not run its built-in MFA or login flows. A deployment
may enable `resource-server` to validate tokens and apply `@PreAuthorize`
authorization rules. If the external IdP integration is enabled, JAVARA
validates the explicitly configured provider tokens and resolves linked local
permissions. Otherwise, the built-in decoder accepts only JAVARA-compatible
tokens. For external users, configure MFA and recovery at the identity
provider; JAVARA's Email OTP and WebAuthn settings do not enforce the IdP's
MFA policy.

```yaml
app:
  security:
    mfa:
      enabled: true
      required: false
      profile: STANDARD
      recovery-mode: DISABLED
      default-method: EMAIL_OTP
      allowed-methods:
        - EMAIL_OTP
        - WEBAUTHN
      challenge-ttl: 5m
      max-attempts: 5
      relying-party-id: auth.example.com
      allowed-origins:
        - https://app.example.com
```

`STANDARD` is the general-purpose profile. It allows Email OTP and WebAuthn;
Email OTP is the default method, and MFA remains optional unless
`required: true` is selected. This mode does not meet ASVS Level 3's prohibition
on email authentication.

Select `PHISHING_RESISTANT` when the deployment requires WebAuthn-only login
MFA:

```yaml
app:
  security:
    mfa:
      enabled: true
      required: true
      profile: PHISHING_RESISTANT
      default-method: WEBAUTHN
      allowed-methods:
        - WEBAUTHN
      challenge-ttl: 5m
      max-attempts: 5
      relying-party-id: auth.example.com
      allowed-origins:
        - https://app.example.com
```

JAVARA rejects a `PHISHING_RESISTANT` configuration at startup unless MFA is
enabled and required, `WEBAUTHN` is the default method, and it is the only
allowed method. This prevents Email OTP from being selected or used as a
risk-step-up fallback. WebAuthn user verification is required for registration
and authentication. Accounts without an enrolled factor can complete the
restricted required-enrollment flow before receiving tokens. If an account is
already risk-flagged and has no usable WebAuthn factor, login is denied and
JAVARA publishes `MfaRecoveryRequiredEvent` for integrations that provide
their own recovery workflow. Encourage users to register a backup
authenticator.

## MFA account recovery

Choose a built-in recovery mode with `make security-setup`; it writes the
selection to the ignored `config/security.yml`. The default `DISABLED`
preserves deployments that do not want administrator-assisted factor reset.
The available values are:

| Mode | Behavior |
|---|---|
| `DISABLED` | Both built-in MFA recovery operations are disabled |
| `ADMIN_ASSISTED` | An authorized administrator resets factors after separate support verification |
| `EMAIL_LINK` | An authorized administrator approves recovery; the user confirms a one-time link at their verified email |
| `BOTH` | Enables both recovery flows |

The recovery paths have different confirmation steps but share the same
support-verification and reenrollment requirements:

```mermaid
flowchart TD
    A[Support verifies the user's identity out of band] --> B[ADMIN with permission, current password, and case reference]
    B --> C{Configured recovery mode}
    C -->|ADMIN_ASSISTED or BOTH| D[Force-reset request]
    D --> E[Reset factors and revoke sessions]
    C -->|EMAIL_LINK or BOTH| F[Authorize email-link request]
    F --> G[Revoke sessions and email a single-use link]
    G --> H[User opens GET confirmation page]
    H --> I[User submits POST confirmation form]
    I --> J[Reset factors]
    E --> K[Next login requires MFA enrollment]
    J --> K
```

Both flows require `mfa-recovery:manage`, an administrator's current password,
and a support case reference. JAVARA records the action for audit. The
administrator or support team must verify the user's identity through a
separate trusted channel before authorizing recovery; neither the API
permission nor an email link performs identity verification. The database
migration grants `mfa-recovery:manage` to the built-in `ADMIN` role; assign it
explicitly to any custom role that should authorize recovery. These endpoints
currently support local accounts in `SINGLE` tenancy mode. Shared-tenant
administrators and external-identity-provider accounts must use their
deployment's separate recovery integration.

`ADMIN_ASSISTED` removes the user's enrolled Email OTP and WebAuthn factors,
deletes outstanding MFA challenges and credentials, revokes active sessions,
clears failed-authentication risk counters, and requires MFA reenrollment at
the next login. When email delivery is enabled, JAVARA sends a security notice
to a verified email; otherwise support must notify the user through a verified
channel.

`EMAIL_LINK` requires an active local account and verified email. After
support verification, an administrator authorizes delivery of a
single-use link. Authorization revokes current sessions immediately. The
link expires after 15 minutes; opening its `GET` page does not consume it, and
the user must submit the confirmation form to reset factors. Successful
completion removes the factors and requires enrollment at the next login.
Tokens are stored as hashes and never returned by the admin API. Redact
recovery tokens from query-string logs and monitoring. SMTP must be enabled
for this mode.

The admin endpoints are
`POST /api/v1/admin/users/{userId}/security/mfa/force-reset` and
`POST /api/v1/admin/users/{userId}/security/mfa/recovery/authorize`.
The email confirmation page is
`GET`/`POST /api/v1/auth/mfa/recovery`. MFA recovery does not reset a
password: the user still needs a valid password to sign in. Use the separate
password-recovery flow if both password and MFA factors are lost. For
external-identity-provider accounts, configure MFA and recovery at the
identity provider instead. For a guided local walkthrough of both built-in
recovery flows, see the [MFA recovery tutorial](../tutorial/mfa-recovery.md).

The profile enforces WebAuthn and user verification, but does not attest or
certify that a credential is a physical hardware security key. Clients must
provide compatible authenticators and define which authenticator types are
acceptable for their assurance requirements. Choosing this profile alone does
not establish ASVS Level 3 compliance; validate the real authenticators,
deployment, all authentication paths, and recovery process.

Set `required: true` in `STANDARD` to require MFA for all accounts. Accounts
without an enrolled factor must enroll the configured default factor during
their next login before tokens are issued. WebAuthn requires the correct
relying-party ID and exact browser origins; production,
staging, and `prod` profiles reject `localhost` relying-party IDs and
non-HTTPS origins. Use HTTPS for deployed applications.

After password verification, login returns `202 Accepted` with
`data.mfaChallenge` and does not issue access or refresh tokens. Clients may
send the optional `mfaMethod` field in the login JSON to select an enrolled,
deployment-allowed method; otherwise JAVARA uses the account's preferred
method (or the configured default for required enrollment). Complete the
challenge through the login MFA verification endpoint to receive tokens.
Access tokens record `amr` values (`pwd` plus `otp` for email, or `hwk` for
WebAuthn), and refresh rotation preserves them.

Authenticated users can inspect policy and enrolled factors at
`GET /api/v1/auth/mfa`. Enrollment, preference, and disable endpoints require
the current password where applicable. Enabling or changing a factor revokes
active sessions. Required policy prevents disabling the last enrolled factor.

Email OTP messages identify their purpose: sign-in codes are labeled as
sign-in verification, while enrollment codes are labeled as MFA setup and
explicitly state that they cannot be used to sign in. The challenge purpose
determines which message is sent; do not rely on the numeric code alone to
identify the workflow.

SMS and WhatsApp enum values are reserved for future provider integrations;
there is currently no phone-number model or delivery provider. The application
fails at startup if either method is listed as allowed without a provider.
Email OTP is not phishing-resistant and does not, by itself, satisfy an ASVS
Level 3 phishing-resistant MFA requirement. MFA is a login control today; it
does not yet provide step-up verification for sensitive operations.
