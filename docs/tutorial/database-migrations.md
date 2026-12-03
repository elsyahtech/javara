# Tutorial: Apply a development schema migration and seed

## What you will do

Add a local products table with Flyway, load the optional sample products, and
verify both steps.

**Difficulty:** Intermediate | **Time:** About 20-30 minutes

## Before you start

- Use a disposable development database.
- Use the Docker-managed PostgreSQL service created by `make install`.
- Complete the [database connection tutorial](database-connection.md) if you
  have not installed local PostgreSQL yet.
- Check the highest migration version in
  `src/main/resources/db/migration/`.

Never edit a migration that has already run on a shared database.

## 1. Add the example migration

Choose the next unused version number. The current JAVARA migration set ends
at `V16`, so the example below uses `V17`. If the migration set has changed,
use its next available number instead. Confirm the destination file does not
exist, then copy the example:

```bash
test ! -e src/main/resources/db/migration/V17__create_products.sql
cp examples/postgres/products/V4__create_products.sql \
  src/main/resources/db/migration/V17__create_products.sql
```

Change `V17` in both commands to your chosen next version. The example creates
a `products` table and index. It is not run automatically while it remains
under `examples/`.

## 2. Start JAVARA

```bash
make run
```

Flyway applies the migration at startup and records it in
`flyway_schema_history`. Check the startup logs for a successful migration.
Do not copy the example seed file into the migration directory; optional seed
data must be run deliberately.

## 3. Load and verify sample products

Open a second terminal at the repository root and run the optional seed file:

```bash
bash scripts/docker-compose.sh exec -T postgres sh -c \
  'exec psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
  < examples/postgres/products/seed-dev.sql
```

Expect the command to finish without a SQL error. Check the sample rows:

```bash
make psql
```

At the PostgreSQL prompt, run:

```sql
SELECT id, name
FROM products
WHERE deleted_at IS NULL
ORDER BY name;
```

Expect two sample products. The seed is for local development only and is safe
to rerun without duplicating those records.

Do not delete an applied migration or edit its contents. See the
[migration and seed guide](../guide/database-migrations-and-seeding.md) for
safe migration, sample-data, and disposable-database practices.
