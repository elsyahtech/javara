# Tutorial: Upgrade stored password hashes

## What you will do

Create a local account with BCrypt, switch the configured algorithm to
Argon2, and verify that the account's hash upgrades after a successful login.

**Difficulty:** Intermediate | **Time:** About 20-30 minutes

## Before you start

- Use the Docker-managed PostgreSQL service from `make install`.
- Use a disposable local database and choose an unused local email address.
- Complete the [first API tutorial](first-api-workflow.md) through ADMIN
  sign-in.
- Select `BEARER` token transport in that tutorial. The account-creation
  request below sends the ADMIN access token in an `Authorization` header.

## 1. Create a test account with BCrypt

Stop JAVARA if it is running. In `config/application.yml`, set
`app.security.password.algorithm` to `BCRYPT` in the existing `app` section:

```yaml
app:
  security:
    password:
      algorithm: BCRYPT
```

Do not add a duplicate `app` section. Start JAVARA:

```bash
make run
```

As the bootstrap ADMIN, create a test USER with a password used only for this
local tutorial. Replace the sample email with an address not already in the
database, and use that same address in the later login and SQL steps:

```bash
curl -i -X POST http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"email":"hash-test@example.com","password":"Local-Only-Hash-Test-9x!"}'
```

Expect `201 Created`. The new account's password is stored as BCrypt.

## 2. Switch to Argon2 and sign in

Stop JAVARA. Change the same setting to `ARGON2`, save the file, and restart:

```yaml
app:
  security:
    password:
      algorithm: ARGON2
```

Sign in as the test USER:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"hash-test@example.com","password":"Local-Only-Hash-Test-9x!"}'
```

Expect `200 OK`. After verifying the password, JAVARA replaces an eligible
legacy hash with the currently configured algorithm.

## 3. Check the hash algorithm without displaying the hash

Open the local database prompt:

```bash
make psql
```

Run this query. It returns only the algorithm label, not the hash:

```sql
SELECT CASE
         WHEN password LIKE '{argon2}%' THEN 'ARGON2'
         WHEN password LIKE '{bcrypt}%' OR password LIKE '$2%' THEN 'BCRYPT'
         ELSE 'OTHER'
       END AS password_algorithm
FROM javara_users
WHERE lower(email) = lower('hash-test@example.com');
```

Expect `ARGON2`. Never query, copy, or share the full password hash. For
legacy formats and migration behavior, see the
[password storage guide](../guide/password-storage.md).
