# Tutorial: Register and verify a local account

## What you will do

This optional tutorial shows how public registration asks a new user to verify
their email address before signing in.

**Difficulty:** Beginner | **Time:** About 10 minutes, plus time to receive
the email.

## Before you start

- Complete [First Run](first-run.md) and leave JAVARA running.
- Use `BEARER` token transport.
- Have access to a test email inbox. The SMTP settings must allow JAVARA to
  send to that inbox.
- Use a new local email address and a local-only password. Do not use
  production credentials.

## 1. Register a new account

Replace the example address with an inbox you can access:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"your-inbox@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `202 Accepted`. The response is intentionally generic.

## 2. Confirm sign-in is blocked before verification

Before opening the verification email, try signing in:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"your-inbox@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `401 Invalid email or password`. The account cannot sign in until its
email address is verified.

## 3. Verify the email address

Open the verification message in the test inbox and follow its link. JAVARA
opens a confirmation page; select **Confirm email** to submit the single-use
token and complete verification. Expect `200 OK`.

Repeat the login request above. Expect `200 OK`.

## If something goes wrong

- If no message arrives, check the SMTP settings in the local
  `config/application.yml` and the JAVARA startup logs. Do not share that
  configuration file.
- If the request returns `429`, stop and wait for the rate-limit period before
  trying again.
- If a link has expired or was already used, request a new verification email
  through the account lifecycle flow.

## Clean up and next

The test account remains in the local database. Stop JAVARA with `Ctrl+C`;
`make db-down` stops local database services without deleting their data.
Continue with the [account lifecycle tutorial](account-lifecycle.md) for
password recovery and email changes.
