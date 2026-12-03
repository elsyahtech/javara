# Tutorial: Enroll and sign in with email OTP

## What you will do

This tutorial enrolls email one-time codes as a second factor, then uses one
to sign in.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes, plus email delivery

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Select `BEARER` token transport in that tutorial. The commands below pass
  the access token in an `Authorization` header.
- Confirm SMTP can deliver to the test account's inbox.
- Sign in as a USER and keep its access token and password available.

## 1. Enroll email OTP

Replace the token and password with the USER's values:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/email/enroll \
  -H "Authorization: Bearer <USER_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"currentPassword":"<USER_PASSWORD>"}'
```

JAVARA emails an eight-digit code. Copy `data.challengeId` from the response
and the code from the inbox.

Verify the enrollment:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/email/enroll/verify \
  -H "Authorization: Bearer <USER_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"challengeId":"<CHALLENGE_ID>","code":"<8_DIGIT_CODE>"}'
```

Expect a successful response showing `EMAIL_OTP` as an enrolled method.
Enrollment revokes active sessions, so sign in again before continuing.

## 2. Sign in with the second factor

Start login and request the email factor:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<USER_EMAIL>","password":"<USER_PASSWORD>","mfaMethod":"EMAIL_OTP"}'
```

Expect `202 Accepted` with `data.mfaChallenge.challengeId`. No access token
is issued yet. Copy the challenge ID and the new code from the email.

Complete login:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/login/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"challengeId":"<CHALLENGE_ID>","code":"<8_DIGIT_CODE>"}'
```

Expect `200 OK` with access and refresh tokens. Replace all angle-bracketed
values locally. Do not share the codes or tokens.

For passkeys, required MFA, and recovery limits, see the
[MFA guide](../guide/mfa.md).
