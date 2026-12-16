# JAVARA

JAVARA is a PostgreSQL-backed Spring Boot REST API and identity platform
starter. This repository contains the PostgreSQL implementation on the
`postgres` branch; other database implementations are not part of this
branch.

## Documentation

Start with the **[JAVARA Guide](docs/guide/README.md)**. It takes you from
getting started to focused guides for configuration, authentication, API
usage, integrations, and operations.

The [documentation portal](docs/README.md) provides the guide, tutorials, and
security reference. Follow the links in the guide to reach detailed
feature-specific documentation.

For a step-by-step walkthrough from a clean clone to your first authenticated
API request, start with [First Run](docs/tutorial/first-run.md), then continue
to the [first API workflow tutorial](docs/tutorial/first-api-workflow.md).
For a multi-organization setup, follow the
[first tenant tutorial](docs/tutorial/first-tenant-workflow.md).
Browse the [feature tutorial index](docs/tutorial/README.md) for account,
security, integration, and operations workflows.

## Requirements

- OS: MacOS, Linux, or Windows
- `git` for cloning the repository
- JDK 25 for building and running the application
- Docker Engine with Docker Compose for PostgreSQL and Redis services
- `make` for installation and application commands
- PostgreSQL 16 (or higher) for the primary database
- Redis 7 (or higher) for runtime services
- SMTP server and valid configuration (mandatory for every installation and used for email delivery)


## Quick start

Requirements: JDK 25, `make`, and Docker with Compose for the default local
services. The installer can offer to install missing prerequisites.

`make install` checks and offers to install missing JDK/Docker prerequisites,
creates protected local credentials and configuration, and starts the local
PostgreSQL and Redis containers. SMTP settings are required; the installer
validates their format but does not test server connectivity.

```bash
git clone https://github.com/elsyahtech/javara.git

cd javara

git switch postgres

make install

make run
```

The API starts at `http://localhost:8080`. Verify it is responding:

```bash
curl http://localhost:8080/
```

On first startup, Flyway creates the schema and JAVARA provisions the
Bootstrap Admin. The default `SINGLE` mode also creates one tenant and assigns
the admin its Tenant Administrator role; `SHARED` starts without a tenant.
The password is stored as a BCrypt or Argon2 hash and removed from local
security configuration after successful bootstrap. Later starts preserve the
stored installation settings and do not recreate the account.

To connect to PostgreSQL and Redis services you already operate, configure
JAVARA first:

```bash
make setup
make run
```

## What JAVARA provides

- PostgreSQL user, tenant membership, role, and permission management
- Built-in authentication with JWT sessions and cookie or bearer transport
- Optional Email OTP and WebAuthn MFA
- Configurable external OIDC identity-provider integration
- Central JWT issuance, public JWKS, and service-to-service authentication
- Email verification, recovery workflows, and Redis-backed authentication
  rate limits

JAVARA is a starter platform, not a complete identity or business service.
Review the production-readiness material linked from the guide before using
JAVARA with real customers or sensitive data.

## Development

Run the complete test suite:

```bash
make test
```

For build, test-service, and targeted test instructions, continue from the
[JAVARA Guide](docs/guide/README.md).
Current project roles and open contributor positions are listed in
[Project Governance](docs/PROJECT-GOVERNANCE.md).

## Technology

- Java 25
- Spring Boot 4.2
- Spring Web MVC and Spring Data JPA
- PostgreSQL 16 and Flyway
- Maven Wrapper, JUnit 5, Mockito, and AssertJ

## Repository layout

```text
config/       Local runtime configuration (ignored by Git)
src/main/     Application source and database migrations
src/test/     Unit and integration tests
docs/         Guide, tutorials, and security references
```
