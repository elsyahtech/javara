# Tutorial: Refresh and revoke a session

## What you will do

Refresh a Bearer session, then log out and confirm that its access token is
revoked.

**Difficulty:** Intermediate | **Time:** About 10-15 minutes

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Select `BEARER` token transport in that tutorial. These commands send the
  refresh token in JSON and the access token in an `Authorization` header.
- Use a disposable USER account in `BEARER` mode.
- Keep its access and refresh tokens from the login response.

## 1. Refresh the session

Send the current refresh token:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"<CURRENT_REFRESH_TOKEN>"}'
```

Expect `200 OK`. Save both returned tokens. Refresh-token rotation is enabled
by default, so discard the old refresh token.

## 2. Log out

Use the newest refresh token:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/logout \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"<CURRENT_REFRESH_TOKEN>"}'
```

Expect `200 OK`. Try the protected profile endpoint with that session's access
token:

```bash
curl -i "http://localhost:8080/api/v1/users/<USER_ID>" \
  -H "Authorization: Bearer <ACCESS_TOKEN>"
```

Expect `401 Authentication is required`. The session is revoked. Replace the
angle-bracketed values locally; never share tokens.

See the [JWT and sessions guide](../guide/jwt-and-sessions.md) for session
limits, expiry, rotation, and cookie transport.
