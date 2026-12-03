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

For example, the shortened response has this shape; the challenge ID and
expiry are generated for each request:

```json
{
  "httpCode": 202,
  "success": true,
  "message": "MFA verification code sent",
  "data": {
    "challengeId": "<CHALLENGE_ID>",
    "method": "EMAIL_OTP",
    "availableMethods": ["EMAIL_OTP"],
    "action": "ENROLL",
    "options": null,
    "expiresAt": "<EXPIRY_TIMESTAMP>"
  }
}
```

Verify the enrollment:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/email/enroll/verify \
  -H "Authorization: Bearer <USER_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"challengeId":"<CHALLENGE_ID>","code":"<8_DIGIT_CODE>"}'
```

Expect a successful response showing `EMAIL_OTP` as an enrolled method.
Enrollment revokes active sessions, so sign in again before continuing.
In the response, check `data.enrolledMethods` for `EMAIL_OTP`; other status
fields and response metadata are omitted from this short example:

```json
{
  "data": {
    "enrolledMethods": ["EMAIL_OTP"]
  }
}
```

## 2. Sign in with the second factor

Start login and request the email factor:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<USER_EMAIL>","password":"<USER_PASSWORD>","mfaMethod":"EMAIL_OTP"}'
```

Expect `202 Accepted` with `data.mfaChallenge.challengeId`. No access token
is issued yet. Copy the challenge ID and the new code from the email. The
shortened response contains a challenge like this:

```json
{
  "httpCode": 202,
  "success": true,
  "data": {
    "mfaChallenge": {
      "challengeId": "<CHALLENGE_ID>",
      "method": "EMAIL_OTP",
      "action": "VERIFY"
    }
  }
}
```

Complete login:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/mfa/login/otp/verify \
  -H "Content-Type: application/json" \
  -d '{"challengeId":"<CHALLENGE_ID>","code":"<8_DIGIT_CODE>"}'
```

Expect `200 OK` with access and refresh tokens under `data`. The token values
are deliberately redacted here; replace all angle-bracketed values locally
and do not share the codes or tokens.

```json
{
  "data": {
    "accessToken": "<ACCESS_TOKEN>",
    "refreshToken": "<REFRESH_TOKEN>"
  }
}
```

For passkeys, required MFA, and recovery limits, see the
[MFA guide](../guide/mfa.md).
