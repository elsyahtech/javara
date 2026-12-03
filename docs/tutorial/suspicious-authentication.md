# Tutorial: Test suspicious-login step-up

## What you will do

Trigger a local risk signal and complete the extra email verification. Use
only a disposable account.

**Difficulty:** Advanced | **Time:** About 20-30 minutes, plus email delivery
**Additional requirements:** Working SMTP delivery to a test inbox and a
disposable USER account.

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Verify a disposable USER account and confirm SMTP works.
- Make sure the account has no enrolled MFA method, so the step-up uses email.
- Keep the correct password and inbox available.

## 1. Configure the local risk threshold

Run the security setup wizard:

```bash
make security-setup
```

If `config/security.yml` already exists, confirm that you want to replace it.
Press Enter to keep the displayed defaults for each setting. This keeps
suspicious-authentication detection enabled and sets failed-login detection to
5 attempts in 10 minutes with `LOCK_AND_NOTIFY`. Confirm the summary to save,
then restart JAVARA.

## 2. Trigger and complete step-up

Send five login requests with the disposable account's email and an incorrect
password within 10 minutes. Do not use the correct password until all five
attempts are sent. The default login rate limit allows 10 requests per minute.

Then send a login request with the correct password:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<USER_EMAIL>","password":"<USER_PASSWORD>"}'
```

Expect `202 Accepted` with `data.mfaChallenge.challengeId`. JAVARA sends a
one-time code to the verified email address when the user has no enrolled MFA
method. Complete the challenge:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/login/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"challengeId":"<CHALLENGE_ID>","code":"<EMAIL_CODE>"}'
```

Expect `200 OK` with access and refresh tokens. Successful step-up clears the
failed-login risk state. Do not repeat this test on a real account. See the
[authentication protection guide](../guide/authentication-protection.md) for
signal defaults, lock actions, and recovery behavior.
