# Tutorial: Make your first authenticated API request

This tutorial uses the bootstrap administrator to create a local USER, then
signs in as that USER and calls an API endpoint that requires authentication.
It uses `SINGLE` mode and Bearer tokens.

## What you will do

Sign in as ADMIN, create a USER, sign in as that USER, and read the USER's
profile.

**Difficulty:** Beginner | **Time:** About 10–15 minutes

## Before you start

- Complete [First Run](first-run.md) and leave JAVARA running.
- Choose `BEARER` token transport during setup.
- Have the local bootstrap administrator email and password.
- Use only local demonstration accounts and passwords.
- The example USER password below is for this disposable local exercise only.
  Never reuse it for a real account or deployment.

## Optional: use Postman instead of `curl`

The steps below use `curl`. If you prefer a graphical API client, import the
[JAVARA First API Postman collection](first-api-postman-collection.json) and
run its requests instead of repeating the numbered `curl` steps.

1. In Postman, create and select an environment named `JAVARA local`.
2. Add these environment variables using your local values:

   | Variable | Value |
   | --- | --- |
   | `baseUrl` | `http://localhost:8080` |
   | `adminEmail` | The administrator email from First Run |
   | `adminPassword` | The administrator password from First Run |
   | `userEmail` | `demo-user@example.com` (choose another local email if this one already exists) |
   | `userPassword` | `Local-Demo-Only-9x!` (local tutorial use only; never reuse) |

3. In Postman, choose **Import** and select the collection JSON file linked
   above. With `JAVARA local` selected, run its four requests in order:
   **1. Login as ADMIN**, **2. Create USER**, **3. Login as USER**, and
   **4. Read USER profile**.

The collection checks the expected HTTP statuses and saves the returned IDs
and access tokens in the selected environment for the next request. Do not
share or export this environment; clear its values after the exercise. If you
use Postman, skip the `curl` steps below.

## 1. Sign in as the administrator

Replace the placeholders with the values you entered during `make install`:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<ADMIN_EMAIL>","password":"<ADMIN_PASSWORD>"}'
```

Replace both placeholders before running the command. Expect `200 OK`. The
response includes an access token, a refresh token, and the administrator's
user ID. Keep the tokens private.

The shortened response below shows where to find those values. Real tokens and
user details will differ, and JAVARA may include additional response metadata:

```json
{
  "httpCode": 200,
  "success": true,
  "message": "Login successful",
  "data": {
    "accessToken": "<ACCESS_TOKEN>",
    "refreshToken": "<REFRESH_TOKEN>",
    "tokenType": "Bearer",
    "user": {
      "id": "<ADMIN_ID>",
      "email": "<ADMIN_EMAIL>"
    }
  }
}
```

Save the administrator ID for the access tutorial:

```bash
ADMIN_ID="<copy-data.user.id-from-login-response>"
```

Read the access token without adding it to shell history:

```bash
printf 'Paste the ADMIN access token: '
read -r -s ADMIN_TOKEN
printf '\n'
```

## 2. Create a USER

Replace the example email and password with values for a disposable local
test account only. The sample password is not for real accounts and must never
be reused:

```bash
curl -i -X POST http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"email":"demo-user@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `201 Created`. Save the new account's `data.id`:

The shortened response below highlights that ID. The actual response contains
additional user fields and may include other metadata:

```json
{
  "httpCode": 201,
  "success": true,
  "data": {
    "id": "<USER_ID>",
    "email": "demo-user@example.com",
    "role": "USER"
  }
}
```

```bash
USER_ID="<copy-data.id-from-create-response>"
```

An administrator-created USER is verified and can sign in immediately.
Public registration is a separate, optional
[email-verification tutorial](public-registration.md).

## 3. Sign in as the USER

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo-user@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `200 OK`. Keep the returned tokens private. Read them into the current
terminal without adding them to shell history:

```bash
printf 'Paste the USER access token: '
read -r -s USER_TOKEN
printf '\nPaste the USER refresh token: '
read -r -s USER_REFRESH_TOKEN
printf '\n'
```

## 4. Read the USER's profile

```bash
curl -i "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `200 OK`. You have made an authenticated API request as the USER.

## If something goes wrong

- If login returns `401`, check the local email/password and that you completed
  First Run with `BEARER` transport.
- If `curl` cannot connect, check that JAVARA is still running in the first
  terminal.
- Do not paste passwords or tokens into chat, screenshots, or source files.

## Next

Continue with [Understand API access, permissions, and logout](understanding-access.md)
to see why some authenticated requests return `403` and how logout revokes a
session. To learn public registration, use the
[optional email-verification tutorial](public-registration.md).
