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
JAVARA publishes `MfaRecoveryRequiredEvent`; a client integration can listen
for this event and invoke its independently verified recovery process. Client
integrations may also call `MfaService.requestRecovery(userId)` after they
independently verify a recovery request. Event listeners are hooks only:
JAVARA does not verify the client's recovery proof or provide an email-based
recovery bypass. Encourage users to register a backup authenticator.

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
