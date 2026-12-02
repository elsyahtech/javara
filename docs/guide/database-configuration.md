# Database configuration and migrations

## Database connection and pooling

`make setup` configures the initial PostgreSQL connection. Use `make db-setup`
later to update the connection or tune its HikariCP pool without rewriting
module, email, or token settings. The command writes
`config/database.yml`, prompts before replacing it, and stores the password in
that Git-ignored file with restricted permissions. It adds the fragment to
`spring.config.import` in `config/application.yml` when needed.
Both `make setup` and `make db-setup` require a PostgreSQL username containing
only letters, numbers, underscores, dots, or hyphens; invalid values are
rejected before configuration is written.

### Local Docker PostgreSQL role

The default `make install` Compose setup initializes the local PostgreSQL
container with `POSTGRES_USER=javara` and `POSTGRES_DB=javara`. The configured
user is the container's bootstrap superuser, so do not assume a `postgres`
login role exists. Use `\du` in `psql` to inspect roles and `\l` to inspect
databases; a database named `postgres` is not a role. The
[first API tutorial](../tutorial/first-api-workflow.md#verify-local-services-and-postgresql-identity)
shows how to connect using the values configured for the running Compose
instance.

This privileged role is intended for the local development container. Use
separate, appropriately restricted database credentials for testing and
production; do not reuse local Compose credentials for a deployment.

The standard pool values are:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 10
      minimum-idle: 2
      connection-timeout: 30000
      validation-timeout: 5000
      idle-timeout: 600000
      max-lifetime: 1800000
```

Timeouts are milliseconds in YAML; `make db-setup` accepts values such as
`30s`, `5s`, and `10m`. Pool size must fit the database connection budget:
account for every JAVARA replica and reserve connections for migrations,
administration, and other services. The defaults are starting values, not a
capacity recommendation for every deployment.

Redis under `spring.data.redis` is required only when authentication rate
limiting is enabled. `make setup` asks for Redis settings only in that case.
PostgreSQL stores application records; Redis stores short-lived rate-limit
counters. Use separate credentials and service instances for development,
testing, and production. Do not use the dedicated integration-test database
as the application database.

`make db-setup` validates pool sizes and timeout ranges before writing. Its
configuration is imported after `config/application.yml`, so these database
settings override the initial database values while leaving other settings
unchanged.

## Migrations

Flyway applies versioned files from `src/main/resources/db/migration` at
startup. Optional sample migrations and seed data belong outside that
directory so they do not run automatically. See
[Database migrations and development seed data](database-migrations-and-seeding.md)
for file naming, a complete example, and safe local instructions. Never edit
a migration that has already been applied to a shared database; add a new
migration instead. Back up important data before deploying a migration.

The initial schema defines user IDs as PostgreSQL `UUID` and timestamps as
`TIMESTAMPTZ` directly in V1 and V2. These migrations are intended for a fresh
database. They do not convert an existing schema; do not point an existing
database at this version without deliberately reconciling its schema and
Flyway history first.

## Concurrency and data safety

PostgreSQL enforces active-email uniqueness with partial unique indexes:
global identities are unique across the installation, while tenant-local
identities are unique within their identity tenant. Soft-deleted users do not
reserve an active email address.

User updates and deletes acquire a row lock before mutation. The entity's
`@Version` field provides an additional stale-state check; a stale update can
return `409 Conflict`. Concurrent creation is checked in the service and
ultimately enforced by the unique index, which remains the final guarantee if
two requests attempt to create the same identity at once.

For endpoint behavior and conflict responses, see
[API and access rules](api-usage.md#common-status-codes).
