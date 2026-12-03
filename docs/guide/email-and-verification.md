# Email delivery and verification

## SMTP and verification settings

Email delivery is enabled by default because public registrations require
email verification. Configure a provider-neutral SMTP connection in
`config/application.yml`; for example, Gmail can be used for local or
low-volume testing with an App Password:

```yaml
spring:
  mail:
    host: smtp.gmail.com
    port: 587
    username: ${SMTP_USERNAME}
    password: ${SMTP_APP_PASSWORD}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
app:
  email:
    enabled: true
    from-address: ${SMTP_USERNAME}
    verification-token-ttl: 24h
    public-base-url: https://api.example.com
```

The YAML example uses environment-variable placeholders for manual or
secret-manager configuration. The default `make install` profile enables the
built-in authentication API and email, so SMTP credentials are required before
the application can start. `make install` and `make setup` (when built-in
authentication is enabled) prompt for the SMTP host, port, username, and
password; password input is hidden. They write the supplied credentials into
the ignored local `config/application.yml`. The installer checks that the
credentials are present, not that the SMTP provider accepts them or can deliver
mail. Gmail requires an App Password rather than the account password.

The local YAML option stores credentials as plaintext. The installer restricts
`config/application.yml` to the owner, and the `config/` Git ignore rule
prevents accidental tracking; neither encrypts the file or protects it from
local users, backups, or file-sharing tools. Keep the file out of
backups/screenshots/logs and shared folders, and rotate credentials if the file
may have been exposed. Verify the ignore rule with
`git check-ignore -v config/application.yml`; never force-add this file. For
production, use a managed secret store rather than plaintext YAML.

The generated public base URL is `http://localhost:8080`; replace it with the
externally reachable HTTPS URL before using a production-like profile.

At startup, JAVARA fails with an actionable message if email is enabled but
the SMTP host, sender address, or a required authentication credential is
missing. With `prod`, `production`, or `staging`, email cannot be disabled
while `auth-api` is enabled; SMTP must use STARTTLS or SSL, and
`app.email.public-base-url` must use HTTPS. For local development, email can
be disabled manually, but verification and security notifications will not be
sent. The standard `make install` flow keeps email enabled.
Automated tests use the isolated `src/test/resources/application.yml`
configuration and do not load SMTP credentials from `config/application.yml`.
Email-specific tests use a test delivery implementation rather than a live SMTP
provider.
Verification tokens are single-use, stored only as SHA-256 hashes, and expire
after `app.email.verification-token-ttl` (24 hours by default).

Verification URLs contain the token in a query parameter. Configure reverse
proxy and access logs to redact the `token` parameter. Email is sent after the
database transaction commits; delivery failures are logged without message
contents, but there is currently no durable outbox or automatic retry.

## Public registration and duplicate email addresses

`POST /api/v1/auth/register` always returns the same `202 Accepted` response
whether the submitted email is new or already associated with an account. The
response includes the same next steps in either case: check the inbox and spam
folder, sign in if an account already exists, or use password recovery. It does
not return account details or reveal whether the address is registered.

### Registration flow: expected outcomes

| Account state when registration is requested | Public response | Inbox and next step |
|---|---|---|
| New eligible address | Generic `202 Accepted` | A single-use verification link is sent. The account cannot sign in until verification succeeds. |
| Existing verified account | The same generic `202 Accepted` | A notice explains that no account was created or changed, and suggests signing in or using password recovery. |
| Existing active account awaiting verification | The same generic `202 Accepted` | A notice explains that verification is pending and points to the most recent verification email. The duplicate request does not rotate or invalidate its link. |

For a new address, registration's `202` acknowledges the request; it does not
confirm account creation. The mailbox is the actionable channel. Opening the
single-use `GET /api/v1/auth/email/verify?token=...` link displays a
confirmation form. Submitting it to `POST /api/v1/auth/email/verify` returns
`200 Email verified successfully`; the verified account can then sign in with
valid credentials. Before verification, login returns the generic invalid
email-or-password response.

The confirmation form is a user-initiated same-origin navigation. Do not add
`null` to `app.web.cors.allowed-origins`: JAVARA handles the exact verification
form request separately when the browser reports `Origin: null` together with
same-origin navigation metadata. Other requests continue to use the configured
CORS allowlist.

These emails do not include roles, credentials, or authentication tokens.

Explicit registration-verification resends and duplicate-account notices share
a recipient-based cooldown: by default, at most one such message per email
address every 15 minutes. The key uses a hash of the normalized address and
the active tenant scope, not the raw email. The existing registration endpoint
limit also applies per client IP (five requests per hour by default). These
controls use Redis when `app.features.rate-limiting` is enabled. Both limits
can be adjusted under `app.middleware.rate-limit.register`; disabling
rate-limiting removes the Redis-backed per-address cooldown.

Repeated requests within the cooldown still receive the same generic `202`
response, but do not cause another email. For pending accounts, use the most
recent verification message. An explicit resend issues a new single-use link
and invalidates any previous registration verification link. An unverified
user can request another registration verification email through the resend
endpoint, subject to the same per-address cooldown.

If a registration, resend, or verification `POST` returns `429`, the endpoint
IP limit is separate from the per-address email cooldown. Check `Retry-After`
and follow the [rate-limit troubleshooting steps](../troubleshoot/authentication-rate-limit-429.md);
do not repeatedly retry or restart the application to clear a Redis counter.
