# Functional and Operational Test Evidence

## Purpose and limits

This record covers functional and operational workflows from the
[tutorials](../tutorial/README.md), including installation, setup, startup,
tenant onboarding, and runtime configuration. It is separate from ASVS
requirement verification. A successful smoke test or tutorial run is not a
security assessment, production-readiness decision, or guarantee that every
configuration works.

The entries below are reconstructed from local test discussions and recorded
automated results through 2026-12-02. Older entries may lack raw artifacts or
exact source SHAs; their quality is stated per row. The local install record
`OPS-MAN-006` is pinned to the final source-tree SHA and records its command,
environment, verification steps, result, and limits.

The 2026-12-02 documentation reconciliation checked the feature catalog
against source test locations and prior run records/checkpoints. Tests were
not rerun just to update this document. The added records `OPS-AUTO-004`,
`OPS-AUTO-005`, and `OPS-MAN-005` reflect previously reported results; dates,
source SHAs, or raw artifacts not retained in that history remain marked as
not recorded.

Statements such as “not recorded” or “not tested” below are limited to the
named scenario or environment. They do not mean that no unit or integration
tests exist; see the Feature Catalog and the automated evidence records before
requesting a test to be repeated.

## Evidence status dimensions

The tables below keep test-source mapping, execution outcome, and evidence
quality in separate columns. Statuses apply only to the workflow and scope
named in that row. `not_recorded` means the records do not establish an
outcome; it does not mean `not_run`. See the [Evidence Standard](../EVIDENCE-STANDARD.md)
for the canonical values and definitions.

## Automated evidence

| Evidence ID | Workflow | Test coverage | Execution result | Evidence quality | Recorded result and build binding / limitations |
|---|---|---|---|---|---|
| `OPS-AUTO-001` | Installer/setup script regression | `mapped` | `passed` | `incomplete` | On 2026-11-29, `./mvnw -q clean test` completed with 314 tests, 0 failures, 0 errors, and 0 skips; the setup-script regression suite also passed. The setup cases included wizard cancellation, passwords with special characters, idempotent imports, malformed configuration, failed writes preserving the prior file, preserving unrelated module settings, and TLS/mTLS toggles. Exact source SHA and raw test artifact were not retained. These tests validate script behavior, not a complete Docker installation or operational deployment. |
| `OPS-AUTO-002` | Setup-generated authentication configuration | `partial` | `passed` | `incomplete` | On 2026-12-01, 25 selected tests and the setup-script test passed after a missing internal HMAC configuration was identified in the fresh setup/login path and corrected. Exact command, source SHA, and per-class test counts were not retained. Treat as a focused regression note, not a reproducible build record. |
| `OPS-AUTO-003` | Project regression suite | `partial` | `passed` | `unpinned` | `make test` completed with 347 tests, 0 failures, and 0 errors on 2026-11-30; the broader run is also recorded as `AUTO-E001` in the [ASVS evidence ledger](../security/assessment/evidence-ledger.md). The run is not tied conclusively to an immutable SHA. It is cross-cutting regression evidence, not proof that each tutorial workflow passed. |
| `OPS-AUTO-004` | Feature-module, Redis rate-limit/failure, and TLS/mTLS regression | `mapped` | `passed` | `incomplete` | A focused Maven run of `FeatureModulesConfigurationTests`, `FeatureModulesIntegrationTests`, `ResourceServerDisabledIntegrationTests`, `ServiceAuthDisabledIntegrationTests`, `RedisRateLimitStoreIntegrationTests`, `RedisUnavailableAfterStartupIntegrationTests`, `AuthRateLimiterTests`, and `MtlsHandshakeIntegrationTests` passed. Retained report details include 9 feature-configuration tests, 7 Redis rate-limit integration tests, 1 Redis failure-after-startup test, and 4 mTLS handshake tests; a total across all selected classes was not retained. Run date and immutable source SHA were not recorded. mTLS uses temporary test certificates and a local test server, not a customer proxy. The post-startup Redis failure is injected through a test store; it is not a physical Redis outage or deployment test. |
| `OPS-AUTO-005` | Backup setup dependency checks | `mapped` | `passed` | `incomplete` | Mocked macOS and Alpine Linux dependency-install flows passed. Exact commands, date, and source SHA were not retained. Mocks do not establish a successful install on every supported host. |
| `OPS-AUTO-006` | Historical PostgreSQL test-service connection limit | `not_mapped` | `failed` | `incomplete` | An earlier `make test` run reported 233 tests, 0 assertion failures, and 9 errors caused by PostgreSQL rejecting connections (`too many clients already`). Exact date, source SHA, and raw reports were not retained. This records a test-service capacity failure, not an application assertion failure. |
| `OPS-AUTO-007` | PostgreSQL test-service rerun with reduced connection pool | `not_mapped` | `passed` | `incomplete` | A rerun with `-Dspring.datasource.hikari.maximum-pool-size=2` passed 233 tests after `OPS-AUTO-006`; a later project run is recorded separately as `OPS-AUTO-003`. Exact date, source SHA, and raw reports were not retained. This records the successful rerun, not a feature-specific test mapping. |
| `OPS-AUTO-008` | Full project regression suite after test-fixture corrections | `mapped` | `passed` | `unpinned` | On 2026-12-02, `make test` passed: `scripts/test-setup-scripts.sh` passed, then Maven ran 399 tests with 0 failures, 0 errors, and 0 skips. The full suite includes the corrected `ApiExceptionTest` assertion against the canonical public-registration message and `ServiceClientCredentialsIntegrationTests` in the explicit built-in-auth/resource-server/service-auth mode with a test-only internal HMAC key. Integration tests used isolated PostgreSQL 16.15 and Redis 7 Testcontainers, not the local application database. The worktree was based on HEAD `efffa492df10fe961a80462dfceb768c89e0deaa` and contained uncommitted changes, including the two corrected test files and setup scripts; this pass is therefore not pinned to a clean commit. This is cross-cutting regression evidence, not proof that every feature or installation workflow passed. |

## Locally observed workflows

| Evidence ID | Tutorial/workflow | Test coverage | Execution result | Evidence quality | Observed outcome and limitations |
|---|---|---|---|---|---|
| `OPS-MAN-001` | [First API workflow](../tutorial/first-api-workflow.md), fresh `SINGLE` setup | `partial` | `passed` | `incomplete` | A fresh PostgreSQL database was configured through `make setup`; connection checks for PostgreSQL and Redis succeeded. After setup was corrected and rerun, the API started and the reported smoke flow covered administrator and user login, profile/list authorization, email registration and verification, duplicate-registration response/notification, and logout followed by rejection of the revoked session. Observed locally on 2026-12-01. Exact source SHA and complete request/response artifacts were not retained. An earlier setup-generated configuration exposed a missing HMAC key during login; the issue was corrected and selected automated tests passed, but the original failure is not itself a successful test. No production SMTP or deployment was tested. |
| `OPS-MAN-002` | [First shared tenant workflow](../tutorial/first-tenant-workflow.md) | `partial` | `passed` | `incomplete` | Local reports describe `SHARED` setup, `make tenant-setup`, invitation acceptance, tenant-key login, tenant member listing, and role/permission checks. A second tenant was also used to check tenant-scoped login and denial of cross-tenant administration. Observed locally around 2026-11-29. Some attempts used an already-existing tenant key or mismatched tenant membership and correctly failed; exact source SHA and raw artifacts were not retained. Do not treat this as exhaustive tenant-isolation testing. |
| `OPS-MAN-003` | [Runtime module selection](../tutorial/runtime-module-selection.md) | `partial` | `passed` | `incomplete` | On 2026-12-01, with `auth-api=false`, built-in login/register/email-change routes returned `404`. `/api/v1/users` returned `404` while `identity-management` was off; after it was enabled, unauthenticated user requests returned `401`. The root endpoint returned its welcome JSON; its HTTP status was not retained. No valid External IdP Bearer token was used, so successful JWT authentication and authorized identity-management operations were not verified. |
| `OPS-MAN-004` | [Registration and account lifecycle](../tutorial/account-lifecycle.md) | `partial` | `passed` | `incomplete` | A new address received a verification message; verification returned `200`, then login succeeded. An existing address received the same generic registration response as a new address and an explanatory email. Local observation on 2026-12-01; exact source SHA not retained. Timing equivalence, delivery reliability under failure, and abuse resistance were not established by this manual run. |
| `OPS-MAN-005` | [Database backup and restore](../tutorial/database-backups.md) | `not_mapped` | `passed` | `incomplete` | A temporary PostgreSQL 16 container test exercised full backup, restore, and cleanup ordering. A PostgreSQL/SeaweedFS S3-compatible run verified backup publication, object checksum/download, and cleanup. The user also confirmed `make backup-setup` succeeded after a setup validation fix. Local testing reported in prior work history; exact date, source SHA, and raw artifacts were not retained. AWS S3, production recovery, and a disaster-recovery drill were not tested. |
| `OPS-MAN-006` | [First API workflow](../tutorial/first-api-workflow.md), installer-managed local services and PostgreSQL identity check | `partial` | `passed` | `unpinned` | On 2026-12-02, ran `make install` on the local macOS environment below. The worktree was based on `efffa492df10fe961a80462dfceb768c89e0deaa` and had uncommitted changes to `scripts/install.sh` and `scripts/test-setup-scripts.sh`; therefore the tested installer is not pinned to that commit. Environment: macOS 15.8.3, Temurin JDK 25.0.5, Docker Engine 29.7.2, Docker Compose 5.4.0, PostgreSQL 16.16, and Redis `7-alpine`. PostgreSQL and Redis Compose services reported healthy. Verification: connect inside `javara-postgres-1` using the configured `POSTGRES_USER`/`POSTGRES_DB`, then run `\conninfo`, `\du`, and `\l`; connection succeeded as `javara` to database `javara`, `\du` showed the `javara` superuser role, and `\l` listed the `javara` and `postgres` databases. Docker Compose database `javara` was the target; host database `javara_test` was not used. `.env` values are intentionally not retained. This evidence covers installation, service health, and database identity only; the API was not started and Flyway migrations were not verified. The earlier port-conflict failure is documented in the [port conflict playbook](../troubleshoot/make-install-port-conflict.md), not counted as a passing test. |
| `OPS-MAN-007` | [First API workflow](../tutorial/first-api-workflow.md), API startup and root endpoint after `make install` | `partial` | `passed` | `incomplete` | On 2026-12-02, after the prior database had been dropped, `make install` initialized the new local database and `make run` started the API on port 8080. PostgreSQL inspection showed 28 application tables plus `flyway_schema_history`; the table set matched the migrations, and Flyway history reported version 16 successful. `curl -i http://127.0.0.1:8080/` returned HTTP 200 with `{"welcome":"Welcome"}`. This verifies migration from the newly initialized database through v16, but is not an upgrade/rollback drill. HEAD was `efffa492df10fe961a80462dfceb768c89e0deaa`; `scripts/install.sh` had uncommitted changes when it generated the local configuration. The application startup does not verify SMTP delivery, administrator login, or post-login bootstrap-secret cleanup. Environment details are as recorded in `OPS-MAN-006`; credentials and raw configuration are intentionally omitted. |

## Tutorial-to-evidence map

The [Feature catalog](../FEATURE-CATALOG.md) is the canonical code-derived
index for the 31 feature areas identified in the Phase 2 source-tree review,
mapping them to implementation, documentation, test locations, and available
evidence. This operational summary shows the main end-to-end flows; it does
not claim that every feature has a completed local or deployment workflow.

| Tutorial area | Automated evidence | Local evidence | Scope and remaining gap |
|---|---|---|---|
| Clean install, setup wizard, and startup | `OPS-AUTO-001`, `OPS-AUTO-002`, `OPS-AUTO-003` | `OPS-MAN-001`, `OPS-MAN-006`, `OPS-MAN-007` | `OPS-MAN-001` covers `make setup` against local PostgreSQL/Redis and a fresh `SINGLE` database. `OPS-MAN-006` verifies installer-managed services and PostgreSQL connectivity; `OPS-MAN-007` verifies `make install` after dropping the prior database, followed by API startup and the root response. The earlier port-conflict failure is documented in Troubleshooting. |
| First authenticated API workflow (`SINGLE`) | Project regression run `OPS-AUTO-003`; focused auth/session run `AUTO-E005`. See [development and testing](../guide/development-and-testing.md) for test execution. | `OPS-MAN-001` | Local smoke flow reported; exact build and raw artifacts unavailable. The aggregate runs are not pinned to this manual build. |
| Shared tenant creation and onboarding | Tenant/invitation test classes are part of `OPS-AUTO-003`; selected global-link and tenant-scope cases are listed in [`AUTO-E006`](../security/assessment/evidence-ledger.md). | `OPS-MAN-002` | A local smoke and selected automated cases cover only the recorded paths; neither is exhaustive tenant-isolation assurance or a staging test. |
| Runtime module selection | Setup and module configuration coverage in `OPS-AUTO-001` and `OPS-AUTO-004`. | `OPS-MAN-003` | Automated configuration/route tests passed. The manual run checked route registration and unauthenticated responses only; it did not use a valid external token. |
| Registration and email verification | Project regression evidence `OPS-AUTO-003`; setup/auth regression `OPS-AUTO-002`; see the [security evidence ledger](../security/assessment/evidence-ledger.md) for ASVS-scoped evidence. | `OPS-MAN-001`, `OPS-MAN-004` | Local happy path and duplicate-address messaging observed; SMTP outage/retry, production delivery reliability, and timing behavior remain unverified. |
| Database migration and upgrade procedures | Migration/schema integration tests are included in the project run `OPS-AUTO-003`; see the [Feature Catalog](../FEATURE-CATALOG.md) for named classes. | `OPS-MAN-001` records fresh-start migration behavior; `OPS-MAN-007` confirms migration of a newly initialized local database through successful Flyway version 16 and a table set matching the migration sources. | Upgrade compatibility and rollback remain unverified. This does not negate the separate backup/restore test below. |
| Backups and restore | `OPS-AUTO-005` | `OPS-MAN-005` | Local PostgreSQL/SeaweedFS validation covered backup, restore, object verification, and cleanup ordering. AWS S3 and production disaster recovery remain untested. |
| TLS, reverse proxy, inbound mTLS, and external deployment | Setup toggles in `OPS-AUTO-001`; application-level handshake/configuration coverage in `OPS-AUTO-004`. | No staging/production-like end-to-end result recorded. | Automated mTLS handshakes cover valid, missing, expired, and untrusted client certificates. External proxy trust, certificate lifecycle, deployment correctness, monitoring, rollback, and disaster recovery are not verified. See the [security assessment](../security/assessment/README.md) for related requirements and limits. |

## Feature-level navigation

The feature list is sourced from controllers, services,
middleware/configuration, and setup/migration code—not from the tutorial
catalog. See the [Feature catalog](../FEATURE-CATALOG.md) for the current
implementation-to-documentation-to-test map. Feature IDs in that catalog link
back to evidence recorded here or in the separate ASVS ledger.

## What to capture next

For each future operational test, record:

1. Evidence ID, date, exact workflow/tutorial step, and expected versus observed
   outcome.
2. The source commit SHA, configuration profile (without secrets), database
   and service type, and relevant runtime versions.
3. Automated command and summary, or a sanitized manual result. Never retain
   credentials, email addresses, tokens, OTPs, private keys, or customer data.
4. Any failure, correction, and retest result as separate observations.
5. Explicitly mark whether the result is local, staging, or production-like.

Do not replace an earlier failure with a later pass: retain both to show what
was found and what was verified after remediation. Keep the ASVS disposition
and requirement-specific evidence in the security assessment records.
