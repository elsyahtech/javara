# Tutorial: From a clean clone to your first authenticated request

This tutorial takes a local JAVARA instance from a fresh clone through setup,
startup, administrator login, user creation, and a protected API request. It
uses the built-in authentication API in `SINGLE` mode with Bearer tokens and
Docker-managed PostgreSQL and Redis. It is for local development, not
production. Use local-only passwords in the examples; do not paste production
credentials or tokens into shell commands, history, or shared terminal logs.

For an existing PostgreSQL/Redis installation, follow
[Getting started: connect to existing services](../guide/getting-started.md#option-b-connect-to-services-you-already-have).
For an External IdP deployment, use the
[External IdP integration guide](../guide/external-idp-integration.md).
For a multi-organization installation, follow the
[first shared tenant tutorial](first-tenant-workflow.md) instead; this
tutorial uses `SINGLE` mode.

## Workflow at a glance

```mermaid
flowchart TD
    A[Clone JAVARA] --> B[make install]
    B --> C[Provide SMTP 
    credentials]
    C --> D[make run]
    D --> E[Sign in as ADMIN]
    E --> F[Create a USER]
    F --> G[Sign in 
    as USER and 
    check permissions]
    G --> H[Log out 
    and confirm 
    token revocation]
    F -. optional .-> I[Public registration 
    and email 
    verification]
```

## 1. Check prerequisites and clone JAVARA

You need Git, `make`, JDK 25, and Docker with Docker Compose. See
[Getting Started: requirements](../guide/getting-started.md#requirements) for
platform-specific setup. `make install` can offer to install missing
prerequisites on supported systems. Docker must be running so the installer can
start local PostgreSQL and Redis containers.

```bash
git clone https://github.com/elsyahtech/javara.git
cd javara
```

## 2. Install local services and create the configuration

```bash
make install
```

Choose these options:

- **Organization mode:** Choose `SINGLE` if JAVARA runs a single organization, or `SHARED` only when running multiple organizations. See the [Shared-mode tenant onboarding guide](../guide/shared-tenant-onboarding.md).
- **Token transport:** Choose `BEARER` for bearer-token authentication, or `COOKIE` for cookie-based sessions. See the [JWT and sessions guide](../guide/jwt-and-sessions.md) for both flows.
- **Service-to-service authentication:** Choose `N` when clients sign in and call the API directly. Choose `Y` only if another service authenticates directly via OAuth client credentials. See the [service-to-service authentication guide](../guide/service-authentication.md).
- **Initial administrator:** Enter an accessible email address and a strong local password to sign in as `ADMIN`. See the [initial administrator guide](../guide/initial-admin.md) for bootstrap details.
- **SMTP:** Prepare your provider's host, port, username, and password before
  installing. `make install` prompts for all four and does not echo the
  password. For Gmail, use an App Password rather than the account password.
- **After installation:** JAVARA starts PostgreSQL and Redis, writes `config/application.yml`, and generates JWT signing keys—without starting the API. Keep the ignored config file private. See [Getting Started: local services](../guide/getting-started.md#option-a-let-javara-create-local-services), and the [Runtime modules guide](../guide/runtime-modules.md) for module options.

### Verify local services and PostgreSQL identity

Check only the services in this Compose project:

```bash
docker compose ps
```

PostgreSQL and Redis should be running and report healthy. The Docker Desktop
window does not determine service health; the Docker Engine and Compose status
do.

Connect using the PostgreSQL role and database configured for this Compose
instance:

```bash
docker compose exec -it postgres sh -lc \
  'printf "POSTGRES_USER=%s POSTGRES_DB=%s\n" "$POSTGRES_USER" "$POSTGRES_DB"; exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

At the `psql` prompt, inspect the connection, roles, and databases:

```text
\conninfo
\du
\l
```

The default local configuration reports `POSTGRES_USER=javara` and
`POSTGRES_DB=javara`; a customized `.env` can use different names. `\du` lists
login roles, while `\l` lists databases. A database named `postgres` in `\l`
does not imply a login role named `postgres` exists. Likewise, running `psql`
without `-U` inside the container uses the container's operating-system user,
often `root`; use the configured `POSTGRES_USER` instead. Exit the pager with
`q` if it opens, then leave `psql` with `\q`.

The local Docker setup's configured `POSTGRES_USER` is a bootstrap
superuser. This is for local development only; production deployments must
use separately provisioned database credentials. See
[Database configuration](../guide/database-configuration.md#local-docker-postgresql-role).

This check verifies service connectivity, not application schema or migration
status. `make run` starts the API and applies Flyway migrations. A database
created on another PostgreSQL server, such as `javara_test`, will not
automatically appear in this Compose instance; use `make setup` to configure
JAVARA for a different existing database.

## 3. Start JAVARA

The installer stores the SMTP credentials in the ignored local
`config/application.yml` and restricts access to the owner. It checks that
credentials are present but does not verify provider authentication or mail
delivery. Do not commit or share the config file. See the
[email guide](../guide/email-and-verification.md#smtp-and-verification-settings)
for details.

If `config/application.yml` was generated by an older installer and still
contains SMTP placeholders, replace those values locally or rerun the updated
`make install` and confirm that it may replace the config.

Start the API:

```bash
make run
```

Keep this terminal open while the API runs. Start a second terminal for the
`curl` examples. The first startup applies Flyway migrations and creates the
bootstrap administrator. If startup reports missing SMTP credentials, check
the `spring.mail.username` and `spring.mail.password` values in the config.

## 4. Confirm the API is running

```bash
curl -i http://localhost:8080/
```

Expect `200 OK` and a response containing `"welcome":"Welcome"`. This confirms
the server is responding; the protected API checks below confirm
authentication and authorization are working too.

## 5. Sign in as the bootstrap administrator

Use the email and password entered during installation:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"<ADMIN_EMAIL>","password":"<ADMIN_PASSWORD>"}'
```

Replace both placeholders before running the command. A successful response
has `200 OK` and includes `data.accessToken`, `data.refreshToken`, and
`data.user`. The bootstrap administrator is already verified and can sign in
without using the email-verification flow.

Store the access token in the current client terminal without adding it to
shell history:

```bash
printf 'Paste data.accessToken: '
read -r -s ADMIN_TOKEN
printf '\n'
```

Record the administrator's `data.user.id` from the login response:

```bash
ADMIN_ID="<copy-data.user.id-from-admin-login>"
```

The administrator can also inspect their active sessions:

```bash
curl -i http://localhost:8080/api/v1/auth/sessions \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

Expect `200 OK` and an entry for the current session.

Confirm that the administrator can list users:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

Expect `200 OK` with a paginated list. On a fresh database, it includes the
bootstrap administrator.

## 6. Create and sign in as a USER

Create a local demonstration account with the administrator token. Replace the
email and password with values appropriate for your local test:

```bash
curl -i -X POST http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"email":"demo-user@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `201 Created`. A user created by an administrator is verified and can
sign in immediately; public self-registration follows a separate email
verification flow. Copy the new account's `data.id` for the next request.

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"demo-user@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `200 OK`. Store the returned `data.accessToken` and
`data.refreshToken` in the same way as the administrator token:

```bash
printf 'Paste USER data.accessToken: '
read -r -s USER_TOKEN
printf '\nPaste USER data.refreshToken: '
read -r -s USER_REFRESH_TOKEN
printf '\n'
```

Set `USER_ID` to the new account's `data.id`:

```bash
USER_ID="<copy-data.id-from-create-response>"
```

The USER can read their own profile:

```bash
curl -i "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

Expect `200 OK`. A baseline USER cannot list all users or read another user's
profile; those requests return `403 Access is denied`. The administrator can
read those accounts with the required permissions.

For example, listing users as the USER is denied:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer $USER_TOKEN"
```

Reading the administrator's profile as the USER is also denied:

```bash
curl -i "http://localhost:8080/api/v1/users/$ADMIN_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

## 7. Log out and confirm session revocation

Logout using the USER's refresh token:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/logout \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$USER_REFRESH_TOKEN\"}"
```

Expect `200 OK`. A subsequent request using that session's access token
returns `401 Authentication is required`:

```bash
curl -i "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Authorization: Bearer $USER_TOKEN"
```

## 8. Optional: exercise public registration and verification

This path needs an email address whose inbox you can access and working SMTP
credentials in the running API environment. Replace the sample address with
a separate real inbox, not the bootstrap administrator's address:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"your-inbox@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect `202 Accepted`. The response is intentionally generic. Before verifying
the address, try logging in:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"your-inbox@example.com","password":"Local-Demo-Only-9x!"}'
```

Expect the generic `401 Invalid email or password` response. Then:

1. For a new eligible address, find the message in the inbox. Opening its
   link displays a confirmation form; submitting the form verifies the
   single-use token and returns `200 Email verified successfully`.
2. Repeat the login request above; expect `200 OK`.

Registering an already-used address still returns the same generic
`202 Accepted`; the mailbox receives the appropriate account-status notice
when the notification cooldown allows it.

For duplicate-address notices, resend cooldowns, and token-handling details,
see the [Email delivery and verification guide](../guide/email-and-verification.md).

## Understanding common responses

- `401 Authentication is required`: the endpoint requires an accepted token,
  but none was supplied or the session has been revoked.
- `401 Invalid email or password`: the login credentials are invalid or the
  account has not completed required email verification.
- `403 Access is denied`: the caller is authenticated but lacks permission.
- `404 Not Found`: the requested route is not enabled, or the requested
  resource is not visible. For example, disabling `auth-api` removes its login
  and registration routes.
- `429 Too Many Requests`: an enabled rate limit was reached; check
  `Retry-After`.
- `503 Service Unavailable`: a required rate-limit service is unavailable.

For browser clients, prefer the
[cookie authentication tutorial](browser-cookie-authentication.md). For
bootstrap-password cleanup and account lifecycle guidance, see the
[initial administrator guide](../guide/initial-admin.md).

When finished, stop the API with `Ctrl+C` in its terminal. To stop the local
database services while keeping their data, run:

```bash
make db-down
```

Do not run `make db-reset` unless you intend to permanently delete the local
database data.
