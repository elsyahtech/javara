# Functional and Operational Test Evidence

## Purpose and limits

This record covers functional and operational workflows from the
[tutorials](../tutorial/README.md), including installation, setup, startup,
tenant onboarding, and runtime configuration. It is separate from ASVS
requirement verification. A successful smoke test or tutorial run is not a
security assessment, production-readiness decision, or guarantee that every
configuration works.

The entries below are reconstructed from local test discussions and recorded
automated results through 2026-12-02. Raw terminal/email artifacts and exact
source SHAs were not consistently retained. Reported outcomes are useful
engineering evidence, but are not independently reproducible from this record
alone.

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

## Evidence status

| Status | Meaning |
|---|---|
| Automated regression passed | The recorded command completed successfully; scope is limited to its test cases. |
| Observed locally | A person reported exercising the listed path on a local instance. |
| Partial | The workflow was exercised only for the stated settings or outcomes. |
| No evidence recorded | No completed test result for the workflow was found in the reviewed records. This is not a failure finding. |

## Automated evidence

| Evidence ID | Workflow | Recorded result | Build binding and limitations |
|---|---|---|---|
| `OPS-AUTO-001` | Installer/setup script regression | On 2026-11-29, `./mvnw -q clean test` completed with 314 tests, 0 failures, 0 errors, and 0 skips; the setup-script regression suite also passed. The setup cases included wizard cancellation, passwords with special characters, idempotent imports, malformed configuration, failed writes preserving the prior file, preserving unrelated module settings, and TLS/mTLS toggles. | Exact source SHA and raw test artifact were not retained. These tests validate script behavior, not a complete Docker installation or operational deployment. |
| `OPS-AUTO-002` | Setup-generated authentication configuration | On 2026-12-01, 25 selected tests and the setup-script test passed after a missing internal HMAC configuration was identified in the fresh setup/login path and corrected. | Exact command, source SHA, and per-class test counts were not retained. Treat as a focused regression note, not a reproducible build record. |
| `OPS-AUTO-003` | Project regression suite | `make test` completed with 347 tests, 0 failures, and 0 errors on 2026-11-30; the broader run is also recorded as `AUTO-E001` in the [ASVS evidence ledger](../security/assessment/evidence-ledger.md). | The run is not tied conclusively to an immutable SHA. It is cross-cutting regression evidence, not proof that each tutorial workflow passed. |
| `OPS-AUTO-004` | Feature-module, Redis rate-limit/failure, and TLS/mTLS regression | A focused Maven run of `FeatureModulesConfigurationTests`, `FeatureModulesIntegrationTests`, `ResourceServerDisabledIntegrationTests`, `ServiceAuthDisabledIntegrationTests`, `RedisRateLimitStoreIntegrationTests`, `RedisUnavailableAfterStartupIntegrationTests`, `AuthRateLimiterTests`, and `MtlsHandshakeIntegrationTests` passed. Retained report details include 9 feature-configuration tests, 7 Redis rate-limit integration tests, 1 Redis failure-after-startup test, and 4 mTLS handshake tests; a total across all selected classes was not retained. | Run date and immutable source SHA were not recorded. mTLS uses temporary test certificates and a local test server, not a customer proxy. The post-startup Redis failure is injected through a test store; it is not a physical Redis outage or deployment test. |
| `OPS-AUTO-005` | Backup setup dependency checks | Mocked macOS and Alpine Linux dependency-install flows passed. | Exact commands, date, and source SHA were not retained. Mocks do not establish a successful install on every supported host. |
| `OPS-AUTO-006` | Historical PostgreSQL test-service connection limit | One earlier `make test` run reported 233 tests, 0 assertion failures, and 9 errors caused by PostgreSQL rejecting connections (`too many clients already`). A rerun with `-Dspring.datasource.hikari.maximum-pool-size=2` passed 233 tests; a later project run is recorded separately as `OPS-AUTO-003`. | Exact date, source SHA, and raw reports were not retained. This records a test-service capacity failure and its workaround, not an application assertion failure. |

## Locally observed workflows

| Evidence ID | Tutorial/workflow | Observed outcome | Status and limitations |
|---|---|---|---|
| `OPS-MAN-001` | [First API workflow](../tutorial/first-api-workflow.md), fresh `SINGLE` setup | A fresh PostgreSQL database was configured through `make setup`; connection checks for PostgreSQL and Redis succeeded. After setup was corrected and rerun, the API started and the reported smoke flow covered administrator and user login, profile/list authorization, email registration and verification, duplicate-registration response/notification, and logout followed by rejection of the revoked session. | Observed locally on 2026-12-01. Exact source SHA and complete request/response artifacts were not retained. An earlier setup-generated configuration exposed a missing HMAC key during login; the issue was corrected and selected automated tests passed, but the original failure is not itself a successful test. No production SMTP or deployment was tested. |
| `OPS-MAN-002` | [First shared tenant workflow](../tutorial/first-tenant-workflow.md) | Local reports describe `SHARED` setup, `make tenant-setup`, invitation acceptance, tenant-key login, tenant member listing, and role/permission checks. A second tenant was also used to check tenant-scoped login and denial of cross-tenant administration. | Observed locally around 2026-11-29. Partial smoke evidence: some attempts used an already-existing tenant key or mismatched tenant membership and correctly failed; exact source SHA and raw artifacts were not retained. Do not treat this as exhaustive tenant-isolation testing. |
| `OPS-MAN-003` | [Runtime module selection](../tutorial/runtime-module-selection.md) | On 2026-12-01, with `auth-api=false`, built-in login/register/email-change routes returned `404`. `/api/v1/users` returned `404` while `identity-management` was off; after it was enabled, unauthenticated user requests returned `401`. The root endpoint returned its welcome JSON; its HTTP status was not retained. | Partial local configuration smoke test. No valid External IdP Bearer token was used, so successful JWT authentication and authorized identity-management operations were not verified. |
| `OPS-MAN-004` | [Registration and account lifecycle](../tutorial/account-lifecycle.md) | A new address received a verification message; verification returned `200`, then login succeeded. An existing address received the same generic registration response as a new address and an explanatory email. | Local observation on 2026-12-01; exact source SHA not retained. Timing equivalence, delivery reliability under failure, and abuse resistance were not established by this manual run. |
| `OPS-MAN-005` | [Database backup and restore](../tutorial/database-backups.md) | A temporary PostgreSQL 16 container test exercised full backup, restore, and cleanup ordering. A PostgreSQL/SeaweedFS S3-compatible run verified backup publication, object checksum/download, and cleanup. The user also confirmed `make backup-setup` succeeded after a setup validation fix. | Local testing reported in prior work history; exact date, source SHA, and raw artifacts were not retained. AWS S3, production recovery, and a disaster-recovery drill were not tested. |

## Tutorial-to-evidence map

The [Feature catalog](../FEATURE-CATALOG.md) is the canonical code-derived
index for the feature areas identified so far, mapping them to implementation,
documentation, test locations, and available evidence. This operational
summary shows the main end-to-end flows; the catalog inventory is still being
checked against the full source tree.

| Tutorial area | Automated evidence | Local evidence | Current assessment |
|---|---|---|---|
| Clean install, setup wizard, and startup | `OPS-AUTO-001`, `OPS-AUTO-002`, `OPS-AUTO-003` | `OPS-MAN-001` | Partial. `make setup` against local PostgreSQL/Redis and a fresh `SINGLE` database is represented. A complete fresh `make install` flow using installer-managed Docker services is not separately evidenced here. |
| First authenticated API workflow (`SINGLE`) | Project regression run `OPS-AUTO-003`; focused auth/session run `AUTO-E005`. See [development and testing](../guide/development-and-testing.md) for test execution. | `OPS-MAN-001` | Local smoke flow reported; exact build and raw artifacts unavailable. The aggregate runs are not pinned to this manual build. |
| Shared tenant creation and onboarding | Tenant/invitation test classes are part of `OPS-AUTO-003`; selected global-link and tenant-scope cases are listed in [`AUTO-E006`](../security/assessment/evidence-ledger.md). | `OPS-MAN-002` | Partial local smoke and selected automated cases exist; neither is exhaustive tenant-isolation assurance or a staging test. |
| Runtime module selection | Setup and module configuration coverage in `OPS-AUTO-001` and `OPS-AUTO-004`. | `OPS-MAN-003` | Automated configuration/route tests passed. The manual run checked route registration and unauthenticated responses only; it did not use a valid external token. |
| Registration and email verification | Project regression evidence `OPS-AUTO-003`; setup/auth regression `OPS-AUTO-002`; see the [security evidence ledger](../security/assessment/evidence-ledger.md) for ASVS-scoped evidence. | `OPS-MAN-001`, `OPS-MAN-004` | Local happy path and duplicate-address messaging observed; SMTP outage/retry, production delivery reliability, and timing behavior remain unverified. |
| Database migration and upgrade procedures | Migration/schema integration tests are included in the project run `OPS-AUTO-003`; see the [Feature Catalog](../FEATURE-CATALOG.md) for named classes. | Fresh startup applied migrations as part of `OPS-MAN-001`; no full upgrade/rollback drill is recorded. | Fresh-install migration behavior is represented; upgrade compatibility and rollback remain unverified. This does not negate the separate backup/restore test below. |
| Backups and restore | `OPS-AUTO-005` | `OPS-MAN-005` | Partial. Local PostgreSQL/SeaweedFS validation covered backup, restore, object verification, and cleanup ordering. AWS S3 and production disaster recovery remain untested. |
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
