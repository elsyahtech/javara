# Development and testing

Use this guide for local build and test commands. For installation and
application startup, begin with [Getting started](getting-started.md).
`make test` is optional for application users; it is a developer regression
check and can be run before `make run`. It uses isolated test services rather
than the application's local database.

## Common commands

Run the complete test suite:

```bash
make test
```

Run only setup and configuration script regression tests:

```bash
make test-setup-scripts
```

Build the application:

```bash
make build
```

The test suite includes unit tests, repository tests, integration tests, and
shell-based setup regression tests in `scripts/test-setup-scripts.sh`.
Unit tests live under `src/test/java/com/elsyah/tech/javara/unit`;
integration tests live under `src/test/java/com/elsyah/tech/javara/integration`.
Integration coverage includes concurrent account creation, updates, deletes,
and update/delete operations.

GitHub Actions runs the setup-script regression tests and Maven `clean verify`
on pull requests targeting `postgres` and pushes to `postgres`. The CI job uses
Temurin Java 25 on Ubuntu; Docker is available for the PostgreSQL and Redis
Testcontainers used by integration tests.

## Integration test services

Integration tests use isolated PostgreSQL 16 and Redis 7 Testcontainers by
default and require Docker to be running. Test containers are temporary and do
not use or modify the application's local database.

To use dedicated test services instead, set all of these environment
variables before running tests:

```text
JAVARA_TEST_POSTGRES_URL
JAVARA_TEST_POSTGRES_USERNAME
JAVARA_TEST_POSTGRES_PASSWORD
JAVARA_TEST_REDIS_HOST
JAVARA_TEST_REDIS_PORT
```

For Redis authentication, also set `JAVARA_TEST_REDIS_USERNAME` and
`JAVARA_TEST_REDIS_PASSWORD`. The PostgreSQL database and Redis instance must
be dedicated to tests because integration tests create and delete test data.
Partial `JAVARA_TEST_*` configuration is rejected; tests never fall back to
`config/application.yml`.

To run only the user concurrency integration tests:

```bash
./mvnw -Dtest='UserConcurrentIntegrationTests' test
```

The same Testcontainers or dedicated-service configuration applies to
individual integration tests. Never point tests at a database containing
data you need.

The test commands above describe automated project coverage. For the recorded
status of installation, setup, tutorial workflows, and operational procedures,
see the [functional and operational scenario matrix](../assessments/functional-operational-testing.md)
and its [automated](../assessments/functional-operational-automated-evidence.md)
and [manual](../assessments/functional-operational-manual-evidence.md) evidence
ledgers.
