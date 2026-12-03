# Tutorial: First Run — install and start JAVARA locally

This short tutorial gets JAVARA's local HTTP service (API) running and checks
that it responds. It uses a fresh `SINGLE` installation with Docker-managed
PostgreSQL and Redis. It is for local development, not production.

## What you will do

Install JAVARA, start the API, and check its welcome response. You do not need
to create an account or understand database commands in this tutorial.

**Difficulty:** Beginner | **Time:** About 15–25 minutes when Docker and the
JDK are ready; installing missing prerequisites can take longer.

## Before you start

- A terminal and `make`. The installer can offer to install JDK 25 and
  Docker/Compose if they are missing. See
  [Getting Started requirements](../guide/getting-started.md#requirements) for
  platform-specific details.
- If Docker is already installed, start Docker Desktop or the Docker Engine
  and wait until it is ready. Docker must be running for the default local
  services.
- SMTP host, port, username, and password for the standard local profile.
  Use a local/test account; for Gmail, use an App Password.
- Do not use production credentials or share `config/application.yml`.

> **SMTP is configured, not tested here.** `make install` asks for these
> settings and saves them locally, but First Run does not send email or check
> delivery. Working email delivery is needed only when you later follow a
> tutorial that sends email, such as email OTP or public registration.

If you already have PostgreSQL and Redis, use
[Getting Started: connect to existing services](../guide/getting-started.md#option-b-connect-to-services-you-already-have).
For a multi-organization installation, use the
[first shared tenant tutorial](first-tenant-workflow.md).

## 1. Clone the repository

```bash
git clone https://github.com/elsyahtech/javara.git
cd javara
```

If you already have the repository, open its folder and skip these commands.

## 2. Install local services and configuration

```bash
make install
```

Choose:

- **Organization mode:** `SINGLE`.
- **Service-to-service authentication:** `N` for this first API walkthrough.
- **Initial administrator:** enter a local email and a strong local password.
- **Token transport:** `bearer`.
- **SMTP:** enter the host, port, username, and password. The password prompt
  does not show what you type.

For other prompts, such as the application name and timezone, accept the
defaults for this walkthrough.

If the installer offers to install a missing prerequisite, read the prompt
before approving system changes. On macOS, installing prerequisites this way
requires Homebrew.

The installer starts PostgreSQL and Redis and writes local settings to the
Git-ignored `config/application.yml`. It does not start the API or check
whether SMTP can deliver mail.
**Expected result:** the command completes without an error and returns you to
the terminal prompt. The API is not running yet.

Check that the local services started:

```bash
docker compose ps
```

PostgreSQL and Redis should both show as running (`Up`). If either is stopped
or restarting, use the troubleshooting steps below before continuing.

## 3. Start JAVARA

```bash
make run
```

Leave this terminal open while JAVARA runs. Wait for startup to complete; the
command stays in the foreground. On first startup, JAVARA applies database
migrations and creates the bootstrap administrator.

## 4. Check that the API responds

Open a second terminal and run:

```bash
curl -i http://localhost:8080/
```

Expect an `HTTP ... 200` status and a response body like:

```json
{"welcome":"Welcome"}
```

Other response headers may differ. This confirms the local API answered the
request. It does **not** test login, protected user endpoints, or email
delivery. Continue to the
[first authenticated API request](first-api-workflow.md) to test login and a
protected endpoint.

## If something goes wrong

- If `make install` reports that a port is already in use, follow the
  [port-conflict steps](../troubleshoot/make-install-port-conflict.md).
- If the installer cannot install a prerequisite, use the platform notes in
  [Getting Started](../guide/getting-started.md#requirements).
- If PostgreSQL or Redis is not running, `make run` exits, or `curl` cannot
  connect, check the `make run` terminal for an error and run
  `docker compose ps` from the repository folder. Start Docker if needed, then
  resolve the reported service error before retrying.
- If the response is not `HTTP ... 200` with the welcome body, do not continue
  as though startup succeeded. Check the
  [troubleshooting guide](../guide/troubleshooting.md) or ask the project
  maintainer with the error message, leaving out passwords and tokens.

## Verify local services and PostgreSQL identity

Optional: this check is not needed to make your first API request. Use it when
troubleshooting a database connection or when you need to confirm which local
role and database the Compose service created.

```bash
docker compose exec -it postgres sh -lc \
  'printf "POSTGRES_USER=%s POSTGRES_DB=%s\n" "$POSTGRES_USER" "$POSTGRES_DB"; exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

At the `psql` prompt, you can inspect the connection, roles, and databases:

```text
\conninfo
\du
\l
```

The defaults are `POSTGRES_USER=javara` and `POSTGRES_DB=javara`; a customized
`.env` may use different names. The local Docker role is a bootstrap
superuser, not a production database account. See
[local Docker PostgreSQL role](../guide/database-configuration.md#local-docker-postgresql-role)
for the production boundary.

## Stop the local services

Stop the API with `Ctrl+C` in its terminal. To stop PostgreSQL and Redis while
keeping their data, run this from the repository folder:

```bash
make db-down
```

Do not run `make db-reset` unless you intend to permanently delete the local
database data.

## Next

Continue with the
[first authenticated API request](first-api-workflow.md). It uses the
bootstrap administrator to create a local USER and call a protected endpoint.
