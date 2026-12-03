# Tutorial: Understand API access, permissions, and logout

## What you will do

Use two local accounts to see the difference between an allowed request, a
denied request, and a request made with a revoked session.

**Difficulty:** Beginner | **Time:** About 10 minutes

## Before you start

- Complete the [first authenticated API request](first-api-workflow.md).
- Keep JAVARA running.
- Use the same terminal where you saved `ADMIN_ID`, `USER_ID`, `USER_TOKEN`,
  and `USER_REFRESH_TOKEN`. If you opened another terminal, enter the USER
  tokens again without displaying or sharing them.

## 1. Confirm the USER can read their own profile

```bash
curl -i "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `200 OK`. The USER is signed in and can read their own profile.

## 2. Try an action the USER is not allowed to perform

Try listing all users:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `403 Access is denied`. The token is valid, but this USER does not have
permission to list every account.

The USER also cannot read the administrator's profile:

```bash
curl -i "http://localhost:8080/api/v1/users/$ADMIN_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `403 Access is denied`.

## 3. Log out and confirm the session is revoked

Logout using the USER's refresh token:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/logout \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$USER_REFRESH_TOKEN\"}"
```

Expect `200 OK`. Now use the same access token to request the USER's profile:

```bash
curl -i "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `401 Authentication is required`: logout revoked the session.

## What the status codes mean

- `401`: the request has no valid authenticated session, or the session was
  revoked.
- `403`: the request is authenticated, but the account lacks permission for
  that action.
- `429`: a rate limit was reached. Stop and wait before trying again.

## If something goes wrong

- If your own-profile request returns `401`, check that you copied the USER's
  access token and that you have not already logged out.
- If an expected `403` returns `200`, stop and report the behavior; do not use
  the local test account for real data.
- If you receive `429`, do not keep retrying. Wait for the rate-limit period.

## Clean up and next

Stop JAVARA with `Ctrl+C`. To stop its local database services without
deleting their data, run `make db-down`. The local accounts remain in the
database.

Continue with [roles and permissions](roles-and-permissions.md) to create a
role and change its permissions, or
[session management](session-management.md) to explore session operations.
