# Tutorial: Register, verify, and recover an account

## What you will do

Use this tutorial to test public registration, email verification, and password
recovery on a local JAVARA instance.

**Difficulty:** Intermediate | **Time:** About 20-30 minutes, plus email delivery

## Before you start

- Start from the [first API tutorial](first-api-workflow.md).
- Keep JAVARA running with SMTP configured.
- Use an inbox and password reserved for local testing.

## 1. Register a user

Replace the sample email and password with local test values:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"you@example.com","password":"Local-Test-Password-9!"}'
```

Expect `202 Accepted`. The response is generic; it does not confirm whether
the address is new. Check the inbox and spam folder.

## 2. Verify the email

1. Open the verification email.
2. Open its link.
3. Select **Confirm email** on the page.

Expect `200 Email verified successfully`. The link is single-use and expires
after 24 hours.

Now sign in:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"you@example.com","password":"Local-Test-Password-9!"}'
```

Expect `200 OK`. Before verification, login returns the generic invalid
credentials response.

## 3. Request a password reset

Request a reset email:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/password/reset/request \
  -H "Content-Type: application/json" \
  -d '{"email":"you@example.com"}'
```

The response is generic whether or not an account can be reset. Open the
password-reset email and follow its link. Enter a new password on the page.
After a successful reset, sign in with the new password; existing sessions are
revoked.

## 4. Try duplicate registration (optional)

Submit the registration request again with the same email. It still returns
the same generic `202 Accepted`. When the notification cooldown allows it, the
inbox explains whether the address already has an account or is awaiting
verification. Repeated requests during the default 15-minute cooldown do not
send another message.

See the [email and verification guide](../guide/email-and-verification.md) for
resends, email changes, and cooldown behavior.
