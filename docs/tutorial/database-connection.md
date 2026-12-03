# Tutorial: Connect JAVARA to an existing PostgreSQL database

## What you will do

Configure an existing PostgreSQL database, then let JAVARA apply its
migrations.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes, database ready

## Before you start

- Create an empty development database and a database user with migration
  permissions.
- Have the database host, port, name, username, and password available.
- Create the initial JAVARA config with `make setup` if it does not exist.

Do not point a new JAVARA version at an existing production database without
reviewing its schema and Flyway history.

## 1. Set the database connection

Run:

```bash
make db-setup
```

Enter the database details when prompted. Keep the default pool settings for a
local development database unless you have a measured reason to change them.
The command writes `config/database.yml`; it does not create the database.

## 2. Start JAVARA and apply migrations

```bash
make run
```

At startup, Flyway applies pending migrations. Confirm the application starts
without a database or migration error, then check:

```bash
curl -i http://localhost:8080/
```

Expect `200 OK`. See the [database guide](../guide/database-configuration.md)
for connection pools and the
[migration guide](../guide/database-migrations-and-seeding.md) before changing
the schema.
