# Tutorial: Create and assign a role

## What you will do

Create a role with `users:read`, assign it to a test user, then remove it and
confirm access changes immediately.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Select `BEARER` token transport in that tutorial. These commands use
  access tokens in `Authorization` headers.
- Keep an ADMIN access token, a USER access token, and the USER's ID.
- Use the local development database and a disposable USER.
- Copy the USER ID from the `data.id` value in the create-user response.

## 1. Check available permissions

```bash
curl -i http://localhost:8080/api/v1/roles/permissions \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>"
```

Find `users:read` in the response. Replace the token placeholder with the
ADMIN token from login.

## 2. Create and assign the role

Create a role:

```bash
curl -i -X POST http://localhost:8080/api/v1/roles \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"key":"LOCAL_ACCOUNT_READER","displayName":"Local account reader","description":"May read user accounts","permissions":["users:read"]}'
```

Expect `201 Created`. Assign it to the disposable USER:

```bash
USER_ID="<USER_ID_FROM_CREATE_RESPONSE>"
curl -i -X PUT "http://localhost:8080/api/v1/users/$USER_ID/roles" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"roles":["LOCAL_ACCOUNT_READER"]}'
```

The response includes both `USER` and `LOCAL_ACCOUNT_READER`. With the same
USER access token, list users:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <USER_ACCESS_TOKEN>"
```

Expect `200 OK`.

## 3. Remove the role and retest

Replace the assignment with the baseline role:

```bash
curl -i -X PUT "http://localhost:8080/api/v1/users/$USER_ID/roles" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"roles":["USER"]}'
```

Retry `GET /api/v1/users` with the same USER token. Expect `403 Forbidden`.
The change applies without a new login. Do not use a production account for
this exercise.

See [API access rules](../guide/api-usage.md#create-and-assign-a-custom-role)
for role audit and tenant-scoped assignments.
