# JAVARA — PostgreSQL REST API

This README describes the JAVARA PostgreSQL implementation on the `postgres` Git branch.

The repository also plans to maintain separate implementations for MySQL, SQL Server, Oracle, SQLite, MongoDB, and ScyllaDB. The code and documentation described here apply only to PostgreSQL.

## Table of Contents

- [Overview](#overview)
- [Documentation](#documentation)
- [Technology Stack](#technology-stack)
- [Current Features](#current-features)
- [Project Structure](#project-structure)
- [Requirements](#requirements)
- [Local Installation](#local-installation)
- [Quick Start](#quick-start)
- [Database Configuration](#database-configuration)
- [Flyway Migrations](#flyway-migrations)
- [Database Migrations and Seed Data Guide](docs/guide/database-migrations-and-seeding.md)
- [Running the Application](#running-the-application)
- [API Reference](#api-reference)
- [Authentication and Authorization](#authentication-and-authorization)
- [Request and Response Format](#request-and-response-format)
- [Validation and Error Handling](#validation-and-error-handling)
- [Password Hashing](#password-hashing)
- [Redis Authentication Rate Limiting](#redis-authentication-rate-limiting)
- [Concurrency and Data Safety](#concurrency-and-data-safety)
- [Testing](#testing)
- [Docker and PostgreSQL](#docker-and-postgresql)
- [Production Readiness](#production-readiness)
- [Known Limitations](#known-limitations)
- [Troubleshooting](#troubleshooting)

## Overview

This starter provides a Spring Boot REST API for basic user CRUD operations backed by PostgreSQL.

The application is organized into controller, service, repository, entity, request, projection, and response layers.

## Documentation

The [documentation index](docs/README.md) links to a structured guide and
step-by-step tutorials for setup, configuration, API use, and business
adoption.

Supported operations include:

- Create a user
- Retrieve all users
- Retrieve users with selected columns
- Retrieve users with pagination
- Retrieve one user by ID
- Update a user
- Soft-delete a user
- Detect duplicate active emails
- Prevent concurrent lost updates

## Technology Stack

- Java 25
- Spring Boot 4.2
- Spring Web MVC
- Spring Data JPA
- Hibernate
- PostgreSQL 16
- Flyway
- Bean Validation
- Spring Security Crypto
- Bouncy Castle
- JUnit 5
- Mockito
- AssertJ
- Maven Wrapper

## Current Features

### Implemented

- PostgreSQL JPA repository
- Native PostgreSQL UUID user IDs (serialized as strings in JSON/JWT)
- Create and update validation
- Soft delete through `deleted_at`
- Active-user email uniqueness
- Email reuse after soft delete
- Entity `@Version` field
- Pessimistic row locking for update and delete
- HTTP 409 conflict responses
- Multiple password hash formats
- Argon2 password encoding for new and updated passwords
- JWT access tokens with rotating, revocable opaque refresh tokens
- Configurable Bearer or HttpOnly cookie token transport
- CSRF protection for cookie transport
- USER/ADMIN roles with user ownership checks
- Public user registration and configurable initial ADMIN bootstrap
- Optional or required email OTP and WebAuthn passkey MFA
- Configurable suspicious-authentication detection and risk-based login step-up
- Redis-backed authentication rate limiting
- Standard success and error response wrapper
- Selected-column projection queries
- Pagination through Spring `Pageable`
- Unit tests
- Repository tests
- Concurrent integration tests against PostgreSQL

### Not Implemented Yet
- API versioning beyond the current URL prefix
- Audit logging
- Production secrets management
- SMS/WhatsApp MFA providers and tenant-specific MFA policy
- MFA step-up verification for sensitive operations
- Full pagination metadata
- PATCH endpoint

These items are intentionally not represented as implemented in this guide.

## Project Structure

```text
config/
├── application.yml   # Local runtime configuration created by make setup/install
└── server.yml        # Optional forwarded-header configuration from make server-setup
src/
├── main/
│   ├── java/com/elsyah/tech/javara/
│   │   ├── controller/
│   │   │   ├── auth/
│   │   │   ├── user/
│   │   │   └── welcome/
│   │   ├── entity/
│   │   │   ├── auth/
│   │   │   └── user/
│   │   ├── exception/
│   │   ├── projection/
│   │   │   └── user/
│   │   ├── repository/
│   │   │   ├── auth/
│   │   │   ├── user/
│   │   │   └── welcome/
│   │   ├── request/
│   │   │   ├── auth/
│   │   │   └── user/
│   │   ├── response/
│   │   │   ├── auth/
│   │   │   ├── common/
│   │   │   ├── user/
│   │   │   └── welcome/
│   │   ├── service/
│   │   │   ├── auth/
│   │   │   ├── common/
│   │   │   ├── user/
│   │   │   └── welcome/
│   │   └── utils/
│   │       └── security/
│   └── resources/
│       └── db/migration/
└── test/
    └── java/com/elsyah/tech/javara/
        ├── unit/
        │   ├── auth/
        │   ├── common/
        │   ├── middleware/
        │   ├── user/
        │   └── welcome/
        └── integration/
```

Application classes and unit tests are organized by layer and then domain.
Auth, user, and welcome requests, responses, entities, projections, controllers,
services, repositories, and their unit tests live under their matching domain
packages. Shared response/service types use `response.common` and
`service.common`; cross-cutting infrastructure tests remain in
`unit.middleware`. Add a new domain package at each relevant layer and place
its unit tests under the matching `unit/<domain>` package.

## Requirements

The project uses the Maven Wrapper. `make install` can install a missing JDK 25 and Docker/Compose after confirmation. On macOS, Homebrew must already be installed. Linux installation is best-effort on Debian/Ubuntu, Fedora, RHEL-compatible distributions, Arch, and openSUSE; unrecognized distributions receive manual setup instructions. Package installation requires root or `sudo`. On Linux systems without an active systemd manager, Docker must already be running or be started manually; `make install` does not try to control a service manager that is unavailable.

## Local Installation

### Install local dependencies

```bash
make install
```

This checks for JDK 25 and Docker Compose, requests confirmation before package installation, creates local-only credentials, and starts PostgreSQL and Redis containers. It does **not** start the REST API, so developers can continue editing the code before running it.

```bash
make run
```

The containers bind to localhost only. PostgreSQL data is kept in a named Docker volume. Use `make db-down` to stop the containers without deleting the data. `make db-reset` permanently deletes local database data and requires typing `DELETE DATA` for confirmation.

### Use existing PostgreSQL and Redis services

If PostgreSQL and Redis are already available, configure them instead of installing Docker-managed services:

```bash
make setup
```

The setup first offers to install JDK 25 if needed, then asks for service connection details, initial ADMIN email/password, token transport, application name (default `JAVARA`), email attribution (default `JAVARA`), and an application timezone (IANA; default `UTC`). Enter `none` to omit the email's “Powered by” attribution. It generates a 3072-bit RSA signing keypair, checks TCP reachability when `nc` is available, then saves the runtime configuration in `config/application.yml` with restricted file permissions. The private key is stored under `config/security/`; these local files are excluded from Git. `make run` loads the configuration.

Run `make jwt-setup` to configure the public issuer URL and API audience used
by child APIs. This command can also add aliases for existing standard token
claims. See the [cross-service JWT integration guide](docs/guide/jwt-integration.md)
for JWKS validation, downstream requirements, and current audience limitations.

Security controls are configured separately with `make security-setup`. It
configures suspicious-authentication detection and response in
`config/security.yml` without adding more security prompts to initial setup.
The file is imported by `config/application.yml`, excluded from Git, and
written with restricted file permissions. See the [security configuration
guide](docs/guide/configuration.md#suspicious-authentication-and-temporary-account-locks).

Use `make server-setup` to choose direct or reverse-proxy forwarded-header
handling. Direct mode is the secure default; proxy mode honors forwarded
headers and requires the operator to secure the proxy-to-application boundary.
See the [reverse proxy configuration guide](docs/guide/configuration.md#reverse-proxies-and-client-ips).

The setup check confirms that the host and port are reachable; the application verifies database and Redis credentials when it starts.

On the first successful startup, the application creates the configured ADMIN account only if that email is unused. It refuses to promote an existing USER. After the ADMIN is created, remove the bootstrap password from `config/application.yml` and set `app.security.bootstrap-admin.enabled` to `false`.

If an existing configuration predates asymmetric signing, run `make jwt-setup`
to generate and configure an RSA keypair without replacing the rest of the
runtime settings. Production-like profiles reject legacy HMAC
signing keys.

### Configure browser CORS

Edit `config/application.yml` to allow a specific frontend origin:

```yaml
app:
  web:
    cors:
      enabled: true
      allowed-origins:
        - https://erp.example.com
      allow-credentials: true
```

Origins must include the scheme and optional port. Cookie transport with CORS enabled requires credentials and explicit origins; wildcard origins are not allowed with credentials. Cookie transport also requires a CSRF token from `GET /api/v1/auth/csrf` to be sent in the `X-XSRF-TOKEN` header on state-changing requests.

Compression, request IDs, security headers, and authentication rate limits are controlled independently by `server.compression.enabled`, `app.web.request-id.enabled`, `app.security.headers.enabled`, and `app.middleware.rate-limit.<endpoint>.enabled`. The HTTP listener remains active; configure its `server.address` and `server.port` instead.

## Quick Start

For a local Docker-managed database and Redis:

```bash
make install
make run
```

For existing database and Redis services:

```bash
make setup
make run
```

The API starts at:

```text
http://localhost:8080
```

## Database Configuration

The local JDBC connection in the Quick Start uses:

| Setting | Default |
|---|---|
| Host | `localhost` |
| Port | `5432` |
| Database | Generated local default: `javara` |
| Username | Generated local default: `javara` |
| Password | Generated locally and stored in the ignored `.env` and `config/` files |

`open-in-view` is disabled. Database work is performed inside service transactions instead of during response serialization.

## Flyway Migrations

Flyway automatically applies migrations from:

```text
src/main/resources/db/migration
```

### Migration List

| Migration | Purpose |
|---|---|
| `V1__create_user.sql` | Creates the initial user table, tenant identity key, scoped email indexes, and optimistic locking |
| `V2__create_refresh_tokens.sql` | Creates hashed refresh-token and session lifecycle storage and indexes |
| `V3__create_oauth2_client_credentials.sql` | Adds service-client credentials |
| `V4__add_email_verification.sql` | Creates email verification token storage and lookup index |
| `V5__add_admin_password_reset.sql` | Creates administrator password recovery and audit records |
| `V6__track_compromised_password_hashes.sql` | Tracks invalidated credentials |
| `V7__create_mfa_support.sql` | Creates MFA methods, password-bound challenges, and passkey storage |
| `V8__create_tenant_and_role_foundation.sql` | Adds tenant/membership and role foundations, identity foreign keys, and authorization revisions |
| `V9__create_role_audit_events.sql` | Records role definition and assignment changes for administrator review |
| `V10__configure_tenant_identity_and_registration.sql` | Adds tenant identity/registration policies and role-bearing invitations |
| `V11__separate_platform_and_tenant_role_administration.sql` | Separates platform role administration from tenant assignments |
| `V12__create_platform_role_audit_events.sql` | Records global role-catalog changes |
| `V13__create_tenant_membership_audit_events.sql` | Records tenant membership suspension and reactivation |

JAVARA migrations do not insert demo users or other example business data.
Flyway applies versioned files in this directory at application startup.
Never edit a migration that has already been applied to a shared database;
add a new migration instead.
The fresh-install migration set creates the current schema in dependency order;
later migrations may add columns, constraints, or indexes to earlier tables.
JAVARA-owned tables use the `javara_` prefix from their initial definition.
This pre-release schema is intended for a fresh, empty database; an older
database with previous Flyway history must not be used.

For naming rules, a complete products-table migration and seed example, and
instructions for running sample data only in development, see the
[Database Migrations and Seed Data Guide](docs/guide/database-migrations-and-seeding.md).

Check migration history:

```bash
make psql
```

Then run:

```sql
SELECT version, description, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

Exit the prompt with `\q`.

## Running the Application

Run tests:

```bash
make test
```

Build the application:

```bash
make build
```

Run the application:

```bash
make run
```

Open a PostgreSQL prompt:

```bash
docker exec -it postgres-db psql -U javara_app -d javara_db
```

## API Reference

Base URL:

```text
/api/v1
```

Except for `/`, registration, login, MFA challenge verification, refresh, and
the cookie-mode CSRF endpoint, requests require authentication. MFA challenge
routes are public only to finish a previously issued challenge. The
user list/create routes require `users:read` or `users:manage`; by default,
the built-in ADMIN role has those permissions. ID-based routes allow the
matching user for self-service or an account with the specific management
permission. Authorization permissions are loaded from PostgreSQL; Redis is
used for rate limiting, not role lookup.

### Welcome

```http
GET /
```

Example:

```bash
curl http://localhost:8080/
```

Response:

```json
{
  "welcome": "Welcome"
}
```

### Create User

Public account creation uses `POST /api/v1/auth/register`; it always creates a `USER`. The user-management create endpoint below is restricted to ADMIN accounts.

```http
POST /api/v1/users
Content-Type: application/json
```

Request:

```json
{
  "email": "user@example.com",
  "password": "password123"
}
```

Example:

```bash
curl -X POST http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <admin-access-token>" \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"password123"}'
```

This endpoint is ADMIN-only. Public registration is documented below.

Duplicate active email for this ADMIN-only endpoint returns `409 Conflict`.
Public registration uses a generic `202 Accepted` response for both new and
already-registered email addresses to prevent account enumeration.

### Authentication and Authorization

```http
POST /api/v1/auth/register
Content-Type: application/json
```

Request:

```json
{
  "email": "user@example.com",
  "password": "password123"
}
```

Example:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"password123"}'
```

Public registration returns the same generic `202 Accepted` response whether
the address is new or already registered. New eligible accounts receive email
verification instructions; the response never returns a user record.

Login:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"password123"}'
```

Cookie mode is the default. A successful login sets the access and refresh tokens in HttpOnly cookies; the browser SDK sends cookies, refreshes after a protected request returns `401`, and retries that request once. The SDK never reads either token. See [`sdk/browser`](sdk/browser) for the browser adapter. Other runtimes can use the same HTTP contract and select Bearer transport with `app.security.jwt.transport: BEARER`.

When an account has MFA enabled or deployment policy requires it, login
returns a `202` challenge without issuing tokens or cookies. Complete the
email OTP or WebAuthn passkey challenge before receiving the session tokens.
MFA configuration and endpoints are documented in the
[configuration guide](docs/guide/configuration.md#multi-factor-authentication)
and [API guide](docs/guide/api-usage.md#mfa-login-and-enrollment).

Access tokens expire after 15 minutes by default and are checked against their active server-side session on protected requests. Logout, password changes, account disablement/deletion, and session termination therefore reject an already-issued access token on its next protected request. By default, sessions expire after 15 minutes of inactivity or a maximum session duration of 12 hours from sign-in. `make security-setup` lets deployments configure idle expiry, maximum session duration, and refresh-token rotation. If the maximum session duration is disabled, the refresh-token TTL becomes the session's fixed maximum lifetime from sign-in (30 days by default); refreshing does not extend that deadline. The YAML setting for this option is `absolute-lifetime-enabled`. Refresh-token rotation is enabled by default: a successful refresh returns a new refresh token and invalidates the old one. Deployments can disable rotation, in which case the same refresh token remains in use until its fixed expiry or session revocation; replay detection is then unavailable.

The secure defaults are intended as a production-oriented baseline for ASVS Level 3 practices, not a compliance guarantee. Changing a setting changes the protections active for that deployment; the [configuration guide](docs/guide/configuration.md#what-each-session-setting-does) explains each mode and its trade-offs.

This is intentional: short-lived access tokens reduce the impact of token theft, while refresh tokens avoid unnecessary password prompts as long as the session is still valid. An expired access token may be refreshed; an expired or revoked session may not. These authentication responses do not by themselves mean the server is broken. The [API guide](docs/guide/api-usage.md#what-happens-when-a-token-expires) explains the expected outcomes and client actions for each case.

The access cookie is sent to API routes; the refresh cookie is scoped to `/api/v1/auth`. Cookie mode enables CSRF protection: the SDK obtains the token from `GET /api/v1/auth/csrf` and sends it in `X-XSRF-TOKEN` for POST/PUT/PATCH/DELETE requests. Logout works with the refresh cookie even after the access cookie expires. Cookies are Secure by default; cross-site deployments must configure `SameSite: None`, HTTPS, CORS credentials, and explicit allowed origins.

`/`, registration, login, MFA challenge verification, refresh, and the
cookie-mode CSRF endpoint are public. MFA challenge routes are public only to
complete a previously issued challenge. All `/api/v1/users/**` routes require
authentication. USER accounts can access their own ID-based user routes; list
and create operations, and all other-user management, require ADMIN.

The initial ADMIN is created from `app.security.bootstrap-admin.email` and `.password` on startup when `enabled: true`. A matching existing USER is never promoted automatically; startup fails with a clear error instead.

Invalid credentials and inactive accounts return the same `401 Unauthorized` message. If a stored password uses an older supported format, it is upgraded to the configured algorithm after successful login.

Too many login requests from one server-resolved network address return `429 Too Many Requests` with a `Retry-After` header. By default, that address is the direct network peer. For reverse-proxy deployments, use `make server-setup` to opt in to forwarded-header handling and follow the proxy trust requirements in the [configuration guide](docs/guide/configuration.md#reverse-proxies-and-client-ips). Redis is required at startup even when all authentication limiters are disabled. JAVARA verifies Redis connectivity before accepting requests and also verifies the rate-limit operation when a limiter is enabled. If Redis becomes unavailable later, limited requests fail closed with `503 Service Unavailable`.

### Find All Users

```http
GET /api/v1/users?page=0&size=20
```

```bash
curl "http://localhost:8080/api/v1/users?page=0&size=20"
```

The endpoint returns selected public user fields and page metadata, including
`totalElements` and `totalPages`. `page` is zero-based (default `0`); `size`
defaults to `20` and must be between `1` and `100`. Results are sorted by
creation time descending with the user ID as a stable tie-breaker. An empty
collection or out-of-range page returns `200 OK` with an empty `data` array.

### Find User by ID

```http
GET /api/v1/users/{id}
```

Set `USER_ID` to an ID returned by user creation or registration. No demo user is seeded.

```bash
USER_ID="<id-from-create-or-register-response>"
curl "http://localhost:8080/api/v1/users/$USER_ID"
```

Success status: `200 OK`

Missing user status: `404 Not Found`

### Find User by ID with Selected Columns

```http
GET /api/v1/users/findUserByIdWithSelectedColumns/{id}
```

```bash
curl "http://localhost:8080/api/v1/users/findUserByIdWithSelectedColumns/$USER_ID"
```

### Update User

```http
PUT /api/v1/users/{id}
Content-Type: application/json
```

```bash
curl -X PUT "http://localhost:8080/api/v1/users/$USER_ID" \
  -H "Content-Type: application/json" \
  -d '{"email":"updated@example.com","password":"newpassword123","isActive":true}'
```

Success status: `200 OK`

Missing user: `404 Not Found`

Duplicate email: `409 Conflict`

Concurrency conflict: `409 Conflict`

This endpoint is currently PUT-style and replaces the mutable user fields in its request.

### Delete User

```http
DELETE /api/v1/users/{id}
```

```bash
curl -X DELETE "http://localhost:8080/api/v1/users/$USER_ID"
```

Deletion is soft:

- `deleted_at` is set to the current timestamp
- The row remains in PostgreSQL
- Normal JPA queries exclude it because of `@SQLRestriction`
- The email can be reused by a new active user

Success status: `200 OK`

Missing or already soft-deleted user: `404 Not Found`

## Request and Response Format

### User Request

| Field | Type | Validation |
|---|---|---|
| `email` | string | Required, valid email, maximum 255 characters |
| `password` | string | Required, 8 to 72 characters |
| `isActive` | boolean | Optional on update |

Currently, create always sets `isActive` to `true`; `request.isActive()` is not used during creation.

### Standard Success Response

```json
{
  "developer": "Elmansyah",
  "httpCode": 200,
  "message": "User found",
  "success": true,
  "version": "v1",
  "contact": "https://www.linkedin.com/in/elmansyah",
  "data": {}
}
```

Additional fields may be included. Reserved fields cannot be overwritten.

### Standard Failure Response

```json
{
  "developer": "Elmansyah",
  "httpCode": 404,
  "success": false,
  "version": "v1",
  "contact": "https://www.linkedin.com/in/elmansyah",
  "error": "User not found"
}
```

## Validation and Error Handling

Validation is performed with Bean Validation:

- Invalid email returns `400 Bad Request`
- Blank email or password returns `400 Bad Request`
- Password shorter than 8 characters returns `400 Bad Request`
- Password longer than 72 characters returns `400 Bad Request`

The exception handler handles:

- `ApiException`
- Data integrity violations
- Active-user duplicate email constraint
- Optimistic locking conflicts
- Pessimistic locking conflicts

Active email uniqueness is scoped by identity model:

```sql
idx_users_global_email_active_unique
idx_users_tenant_email_active_unique
```

Global identities (`identity_tenant_id IS NULL`) have a unique email across
the installation. Tenant-local identities have a unique email within their
identity tenant. Pending-email indexes follow the same scope.

A duplicate active email returns:

```json
{
  "httpCode": 409,
  "success": false,
  "error": "Email already exists"
}
```

## Password Hashing

New and updated passwords use the algorithm configured for the application. The default is Argon2.

Password hashing utilities are located in:

```text
com.elsyah.tech.javara.utils.security
├── PasswordAlgorithm
└── PasswordHashService
```

Choose the algorithm in `config/application.yml`:

```yaml
app:
  security:
    password:
      algorithm: ARGON2
```

Supported configuration values are `ARGON2` and `BCRYPT`. The setting is case-insensitive. For example, set it to `BCRYPT` to make create/update operations encode new passwords with BCrypt.

Argon2 is the recommended default. SHA-256 and MD5 are accepted only for verifying legacy password hashes; they cannot be selected for new password hashes.

Supported formats are:

| Format | Prefix | Usage |
|---|---|---|
| Argon2 | `{argon2}` | Default for new passwords |
| BCrypt | `{bcrypt}` or raw `$2...` | Legacy verification and migration |
| SHA-256 | `{sha256}` or `sha256:` | Legacy verification and migration |
| MD5 | `{md5}` or `md5:` | Legacy verification only |
| Raw SHA-256 | 64 hexadecimal characters | Legacy verification |
| Raw MD5 | 32 hexadecimal characters | Legacy verification |

Example Argon2 value:

```text
{argon2}$argon2id$v=19$m=65536,t=3,p=4$...
```

`PasswordHashService.matches(...)` verifies a raw password against any supported format. `requiresUpgrade(...)` identifies hashes that should be upgraded to the currently configured algorithm after a successful authentication flow. A successful login transparently upgrades a legacy hash.

Legacy formats remain verifiable for compatibility, but:

- Argon2 is the default for new passwords.
- Only Argon2 and BCrypt can be selected for new passwords.
- SHA-256 and MD5 hashes are upgraded to the configured algorithm after the user's next successful login.

## Redis Authentication Rate Limiting

The login, registration, and refresh endpoints use independent Redis fixed-window counters per server-resolved client address (the direct network peer by default). Redis stores only short-lived counters; PostgreSQL remains the source of truth for application data. The limiter runs before request validation and password hashing, so malformed requests also count toward the limit.

Defaults allow 10 login requests per address per minute, 5 registrations per address per hour, and 30 refresh requests per address per minute. Configure each policy independently:

```yaml
app:
  middleware:
    rate-limit:
      login:
        max-requests: 10
        window: 1m
        key-prefix: javara:local:login
      register:
        enabled: true
        max-requests: 5
        window: 1h
        key-prefix: javara:local:register
      refresh:
        enabled: true
        max-requests: 30
        window: 1m
        key-prefix: javara:local:refresh
```

Each endpoint accepts `enabled`, `max-requests`, `window`, and `key-prefix`. Spring environment variable equivalents use the `APP_MIDDLEWARE_RATE_LIMIT_<LOGIN|REGISTER|REFRESH>_` prefix, for example `APP_MIDDLEWARE_RATE_LIMIT_REGISTER_MAX_REQUESTS`. Use distinct key prefixes for environments sharing a Redis server. Redis connection settings use Spring Boot's `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT`, `SPRING_DATA_REDIS_USERNAME`, and `SPRING_DATA_REDIS_PASSWORD` properties.

The counter increment and expiration are performed atomically in Redis. Redis is a required application dependency: startup verifies it is reachable before the application accepts requests, regardless of whether authentication limiters are enabled. When a limiter is enabled, startup also verifies the rate-limit operation. If Redis becomes unavailable after startup, affected requests return `503` rather than bypassing the limiter. The generated configuration uses `server.request.header.forwarded.strategy: none`, so limits use the direct network peer and client-supplied forwarding headers are ignored. Run `make server-setup` to opt in to `framework` handling behind a reverse proxy. This makes Spring honor forwarded headers; it does not verify the proxy identity or enforce a trusted-proxy allowlist. Only enable it when the application port is private to the proxy and the proxy removes client-supplied forwarding headers and writes canonical values. The setup scripts bind the local app to loopback. See the [proxy configuration guide](docs/guide/configuration.md#reverse-proxies-and-client-ips) for Nginx and Traefik examples. Exceeded limits return `429` with `Retry-After`.

## Concurrency and Data Safety

The PostgreSQL implementation contains these concurrency protections:

### Unique Active Email

A pair of partial unique indexes enforces active-email uniqueness globally
for global identities and within the identity tenant for tenant-local
identities:

```sql
CREATE UNIQUE INDEX idx_users_global_email_active_unique
ON javara_users (email)
WHERE identity_tenant_id IS NULL AND deleted_at IS NULL;

CREATE UNIQUE INDEX idx_users_tenant_email_active_unique
ON javara_users (identity_tenant_id, email)
WHERE identity_tenant_id IS NOT NULL AND deleted_at IS NULL;
```

### Pessimistic Row Lock

Update and delete acquire a PostgreSQL row lock before mutating the entity.

This prevents simultaneous update/delete operations from bypassing each other and reducing lost-update risks.

### Optimistic Locking

The `version` column is managed by JPA `@Version`.

This provides an additional stale-state check. A stale entity update can return HTTP `409 Conflict`.

### Concurrent Create

The service first checks whether an email exists, then attempts `saveAndFlush`.

The unique index remains the final guarantee if multiple requests check and insert simultaneously.

### Concurrent Update

Pessimistic locking serializes update and delete operations for the same row.

Concurrent requests against different rows can still proceed independently.

## Testing

The test suite includes unit and integration tests, plus shell-based setup and
configuration regression tests in `scripts/test-setup-scripts.sh`.

### Unit Tests

Unit tests are under:

```text
src/test/java/com/elsyah/tech/javara/unit
```

They cover:

- Controllers
- Services
- Repositories
- Request validation
- Response wrappers
- Exception handling
- Entity and projection mappings

### Concurrent Integration Tests

Concurrent integration tests are under:

```text
src/test/java/com/elsyah/tech/javara/integration
```

They cover:

- Duplicate email creation through concurrent threads
- Concurrent updates
- Concurrent deletes
- Concurrent update/delete operations

Run everything:

```bash
make test
```

Run only the setup and configuration script regression tests:

```bash
make test-setup-scripts
```

Integration tests use isolated PostgreSQL 16 and Redis 7 Testcontainers by default and require a running Docker daemon. `make install` can install Docker when it is unavailable. Test containers are temporary and do not use or modify the application's local database.

To use dedicated test services instead, set all of these environment variables before running tests:

```text
JAVARA_TEST_POSTGRES_URL
JAVARA_TEST_POSTGRES_USERNAME
JAVARA_TEST_POSTGRES_PASSWORD
JAVARA_TEST_REDIS_HOST
JAVARA_TEST_REDIS_PORT
```

For Redis authentication, also set `JAVARA_TEST_REDIS_USERNAME` and `JAVARA_TEST_REDIS_PASSWORD`. The PostgreSQL database and Redis instance must be dedicated to tests because integration tests create and delete test data. Partial `JAVARA_TEST_*` configuration is rejected; tests never fall back to `config/application.yml`.

Run only concurrent integration tests:

```bash
./mvnw -Dtest='UserConcurrentIntegrationTests' test
```

The same Testcontainers or dedicated-service configuration applies to individual integration tests.

## Docker and PostgreSQL

Start PostgreSQL:

```bash
docker start postgres-db
```

Stop PostgreSQL:

```bash
docker stop postgres-db
```

Connect to the database:

```bash
docker exec -it postgres-db psql -U javara_app -d javara_db
```

Useful SQL commands:

```sql
\dt
\d javara_users
SELECT * FROM flyway_schema_history;
SELECT id, email, is_active, deleted_at, version
FROM javara_users;
```

## Production Readiness

The current implementation is suitable as a strong starter, learning project, or foundation for a small service. It is not yet complete for an internet-facing production service.

Additional production work is required before handling real accounts or sensitive data.

### Required Before Production

1. Configure signing/database credentials through a production secret manager.
2. Configure Redis authentication, TLS, availability, and monitoring for production rate limiting.
3. Add deadlock/lock timeout handling.
4. Add structured logging and request tracing.
5. Add health checks and metrics.
6. Add HTTPS/TLS at the gateway or reverse proxy.
7. Configure and regularly test database backup and restore procedures. See
   the [optional JAVARA backup guide](docs/guide/getting-started.md#optional-database-backups).
8. Add database connection-pool monitoring.
9. Add CI/CD database migration checks.
10. Add load and concurrent integration tests to CI.

Review the [production and business adoption guide](docs/guide/production-and-adoption.md)
for product boundaries such as tenant isolation, account recovery, and
registration policy.

## Known Limitations

- Access-token revocation depends on a database-backed session check on protected requests; its production load and database-outage behavior have not been load-tested.
- Authentication rate limiting uses fixed windows keyed by the server-resolved client address (the direct peer by default; proxy-forwarded only when enabled) and, in `SHARED` mode, the active tenant.
- The application returns `503` for limited authentication requests if Redis becomes unavailable after startup; Redis is required at startup in every configuration.
- Create ignores `request.isActive()` and always creates an active user.
- Concurrent HTTP behavior should also be tested through MockMvc or a running HTTP server.
- Lock timeout and deadlock retry behavior are not yet standardized.
- A generic database outage currently is not distinguished from a constraint conflict.
- Login/refresh tokens are returned in the response only when Bearer transport is configured.
- `SHARED` mode supports JAVARA's tenant-scoped built-in user and role APIs only; service-to-service authentication is disabled because service clients are not tenant-bound. Application-owned data and operational systems still need their own tenant-isolation design and verification. Email verification and password-recovery flows remain subject to the ASVS assessment and deployment evidence described in the security documentation.

## Troubleshooting

For setup and runtime recovery steps, see the
[Troubleshooting guide](docs/guide/troubleshooting.md).

### Connection Refused

Confirm PostgreSQL is running:

```bash
docker ps
```

Confirm port `5432` is available:

```bash
docker port postgres-db
```

### Authentication Failed

Confirm the configured username and password match PostgreSQL:

```bash
docker exec postgres-db psql -U javara_app -d javara_db -c "SELECT current_user;"
```

### Flyway Migration Error

Check migration history:

```bash
docker exec postgres-db psql -U javara_app -d javara_db \
  -c "SELECT * FROM flyway_schema_history;"
```

Do not repair or change an applied migration file. Add a new migration or explicitly repair the Flyway history only in a controlled environment.

### Duplicate Email

The API returns `409 Conflict` when an active user already has the email.

The same email can be reused after the existing user is soft-deleted.

### Concurrent Conflict

HTTP `409 Conflict` means that the resource changed while the request was being processed or another request won the database conflict.

The client should read the latest resource state and retry safely if the operation is safe to repeat.

### Integration Test Cannot Connect

Verify that PostgreSQL is running and accepts local connections:

```bash
psql "postgresql://javara_app@localhost:5432/javara_db"
```

Ensure the test and application use the same database version and migrations.
