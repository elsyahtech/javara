# `make install` reports a local port is already in use

## Symptom

The installer reports an error such as:

```text
Local port 5432 is already in use. Use make setup for existing services or change the port in .env and retry.
```

## Cause

The default Docker-managed setup needs its configured host ports for
PostgreSQL and Redis, commonly `5432` and `6379`. Another local database,
Redis server, or container may already be listening on one of those ports.
This is a port conflict, not evidence that PostgreSQL data or the JAVARA
database is corrupt.

The Docker Desktop window does not determine service health. Use Docker Engine
and Compose status to check whether the project services are running.

## Resolution

1. Check services belonging to this project with `docker compose ps`. This is
   more useful than `docker container ls -a`, which also lists unrelated
   containers. If the project services are already running, use
   `make db-down` to stop them without deleting their data before switching to
   an existing host service.
2. Choose one setup path:
   - To use PostgreSQL and Redis that are already available, run `make setup`
     and enter those services' connection details.
   - To use Docker-managed services, stop or reconfigure the service occupying
     the configured host port, or change the local port configuration in the
     ignored `.env` file before retrying. Do not share `.env` contents.
3. Rerun `make install` and verify the project services and PostgreSQL
   identity using the
   [first API tutorial](../tutorial/first-api-workflow.md#verify-local-services-and-postgresql-identity).
   `make install` does not start the API or apply Flyway migrations.

## Earlier installer attempts

Older installer revisions could reach the port check after writing local
configuration, and starting the installer may also make Docker Desktop launch.
The current installer checks configured ports before starting Docker services
or writing runtime configuration. If an earlier failed attempt left `.env` or
`config/` files, inspect and preserve them rather than deleting them blindly;
they may contain local credentials or signing keys. Do not run `make db-reset`
to resolve a port conflict.
