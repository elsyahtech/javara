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

## Locally observed workflows

| Evidence ID | Tutorial/workflow | Observed outcome | Status and limitations |
|---|---|---|---|
| `OPS-MAN-001` | [First API workflow](../tutorial/first-api-workflow.md), fresh `SINGLE` setup | A fresh PostgreSQL database was configured through `make setup`; connection checks for PostgreSQL and Redis succeeded. After setup was corrected and rerun, the API started and the reported smoke flow covered administrator and user login, profile/list authorization, email registration and verification, duplicate-registration response/notification, and logout followed by rejection of the revoked session. | Observed locally on 2026-12-01. Exact source SHA and complete request/response artifacts were not retained. An earlier setup-generated configuration exposed a missing HMAC key during login; the issue was corrected and selected automated tests passed, but the original failure is not itself a successful test. No production SMTP or deployment was tested. |
| `OPS-MAN-002` | [First shared tenant workflow](../tutorial/first-tenant-workflow.md) | Local reports describe `SHARED` setup, `make tenant-setup`, invitation acceptance, tenant-key login, tenant member listing, and role/permission checks. A second tenant was also used to check tenant-scoped login and denial of cross-tenant administration. | Observed locally around 2026-11-29. Partial smoke evidence: some attempts used an already-existing tenant key or mismatched tenant membership and correctly failed; exact source SHA and raw artifacts were not retained. Do not treat this as exhaustive tenant-isolation testing. |
| `OPS-MAN-003` | [Runtime module selection](../tutorial/runtime-module-selection.md) | On 2026-12-01, with `auth-api=false`, built-in login/register/email-change routes returned `404`. `/api/v1/users` returned `404` while `identity-management` was off; after it was enabled, unauthenticated user requests returned `401`. The root endpoint returned its welcome JSON; its HTTP status was not retained. | Partial local configuration smoke test. No valid External IdP Bearer token was used, so successful JWT authentication and authorized identity-management operations were not verified. |
| `OPS-MAN-004` | [Registration and account lifecycle](../tutorial/account-lifecycle.md) | A new address received a verification message; verification returned `200`, then login succeeded. An existing address received the same generic registration response as a new address and an explanatory email. | Local observation on 2026-12-01; exact source SHA not retained. Timing equivalence, delivery reliability under failure, and abuse resistance were not established by this manual run. |

## Tutorial-to-evidence map

The [Feature catalog](../FEATURE-CATALOG.md) is the canonical code-derived
index for the feature areas identified so far, mapping them to implementation,
documentation, test locations, and available evidence. This operational
summary shows the main end-to-end flows; the catalog inventory is still being
checked against the full source tree.

| Tutorial area | Automated evidence | Local evidence | Current assessment |
|---|---|---|---|
| Clean install, setup wizard, and startup | `OPS-AUTO-001`, `OPS-AUTO-002`, `OPS-AUTO-003` | `OPS-MAN-001` | Partial. `make setup` against local PostgreSQL/Redis and a fresh `SINGLE` database is represented. A complete fresh `make install` flow using installer-managed Docker services is not separately evidenced here. |
| First authenticated API workflow (`SINGLE`) | Unit/integration coverage is included in the project suite; see [development and testing](../guide/development-and-testing.md). | `OPS-MAN-001` | Local smoke flow reported; exact build and raw artifacts unavailable. |
| Shared tenant creation and onboarding | Tenant and invitation integration tests are part of the project test suite; their scope is in the test sources, not a substitute for this local workflow. | `OPS-MAN-002` | Partial local smoke coverage; not a full tenant-isolation assurance. |
| Runtime module selection | Setup-script configuration tests in `OPS-AUTO-001` | `OPS-MAN-003` | Partial. Route registration and unauthenticated responses were checked; valid external-token operation was not. |
| Registration and email verification | Automated email/auth tests are part of the project suite; see the [security evidence ledger](../security/assessment/evidence-ledger.md) for ASVS-scoped evidence. | `OPS-MAN-001`, `OPS-MAN-004` | Local happy path and duplicate-address messaging observed; SMTP outage/retry and timing behavior remain unverified operationally. |
| Database migration and upgrade procedures | Migration integration tests exist in the project suite. | Fresh startup applied migrations as part of `OPS-MAN-001`; no full upgrade/rollback drill is recorded. | Partial. Fresh-install migration behavior is not equivalent to upgrade compatibility or rollback verification. |
| Backups and restore | No completed test result recorded here. | No completed local or external restore drill recorded. | No evidence recorded. The [backup tutorial](../tutorial/database-backups.md) is procedural guidance, not proof of a restore. |
| TLS, reverse proxy, inbound mTLS, and external deployment | Setup toggles have automated regression coverage in `OPS-AUTO-001`; no full deployment validation is recorded here. | No staging/production-like end-to-end result recorded. | No evidence recorded for deployment correctness, certificate lifecycle, proxy trust, monitoring, rollback, or disaster recovery. See the [security assessment](../security/assessment/README.md) for related security requirements and limitations. |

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
