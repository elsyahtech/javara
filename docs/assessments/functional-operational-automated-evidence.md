# JAVARA Phase 1 Automated Evidence

Detailed records for automated tests referenced by the [functional and operational scenario matrix](functional-operational-testing.md).
Evidence IDs, execution status, results, limitations, and provenance are retained here.

## Automated evidence

Each record separates its coverage mapping, execution state, result, and provenance.
The narrative below each summary table states the tested scope and limitations.

### <a id="ops-auto-001"></a>OPS-AUTO-001 — Installer/setup script regression

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-11-29, `./mvnw -q clean test` completed with 314 tests, 0 failures, 0 errors, and 0 skips; the setup-script regression suite also passed. The setup cases included wizard cancellation, passwords with special characters, idempotent imports, malformed configuration, failed writes preserving the prior file, preserving unrelated module settings, and TLS/mTLS toggles. Exact source SHA and raw test artifact were not retained. These tests validate script behavior, not a complete Docker installation or operational deployment.

### <a id="ops-auto-002"></a>OPS-AUTO-002 — Setup-generated authentication configuration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-01, 25 selected tests and the setup-script test passed after a missing internal HMAC configuration was identified in the fresh setup/login path and corrected. Exact command, source SHA, and per-class test counts were not retained. Treat as a focused regression note, not a reproducible build record.

### <a id="ops-auto-003"></a>OPS-AUTO-003 — Project regression suite

| Field | Value |
|---|---|
| Automated-test mapping | `partial` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

`make test` completed with 347 tests, 0 failures, and 0 errors on 2026-11-30; the broader run is also recorded as `AUTO-E001` in the [ASVS evidence ledger](../security/assessment/evidence-ledger.md). The run is not tied conclusively to an immutable SHA. It is cross-cutting regression evidence, not proof that each tutorial workflow passed.

### <a id="ops-auto-004"></a>OPS-AUTO-004 — Feature-module, Redis rate-limit/failure, and TLS/mTLS regression

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

A focused Maven run of `FeatureModulesConfigurationTests`, `FeatureModulesIntegrationTests`, `ResourceServerDisabledIntegrationTests`, `ServiceAuthDisabledIntegrationTests`, `RedisRateLimitStoreIntegrationTests`, `RedisUnavailableAfterStartupIntegrationTests`, `AuthRateLimiterTests`, and `MtlsHandshakeIntegrationTests` passed. Retained report details include 9 feature-configuration tests, 7 Redis rate-limit integration tests, 1 Redis failure-after-startup test, and 4 mTLS handshake tests; a total across all selected classes was not retained. Run date and immutable source SHA were not recorded. mTLS uses temporary test certificates and a local test server, not a customer proxy. The post-startup Redis failure is injected through a test store; it is not a physical Redis outage or deployment test.

### <a id="ops-auto-005"></a>OPS-AUTO-005 — Backup setup dependency checks

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

Mocked macOS and Alpine Linux dependency-install flows passed. Exact commands, date, and source SHA were not retained. Mocks do not establish a successful install on every supported host.

### <a id="ops-auto-006"></a>OPS-AUTO-006 — Historical PostgreSQL test-service connection limit

| Field | Value |
|---|---|
| Automated-test mapping | `not_mapped` |
| Execution status | `completed` |
| Result | `failed` |
| Evidence provenance | `incomplete` |

An earlier `make test` run reported 233 tests, 0 assertion failures, and 9 errors caused by PostgreSQL rejecting connections (`too many clients already`). Exact date, source SHA, and raw reports were not retained. This records a test-service capacity failure, not an application assertion failure.

### <a id="ops-auto-007"></a>OPS-AUTO-007 — PostgreSQL test-service rerun with reduced connection pool

| Field | Value |
|---|---|
| Automated-test mapping | `not_mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

A rerun with `-Dspring.datasource.hikari.maximum-pool-size=2` passed 233 tests after [`OPS-AUTO-006`](functional-operational-automated-evidence.md#ops-auto-006); a later project run is recorded separately as [`OPS-AUTO-003`](functional-operational-automated-evidence.md#ops-auto-003). Exact date, source SHA, and raw reports were not retained. This records the successful rerun, not a feature-specific test mapping.

### <a id="ops-auto-008"></a>OPS-AUTO-008 — Full project regression suite after test-fixture corrections

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

On 2026-12-02, `make test` passed: `scripts/test-setup-scripts.sh` passed, then Maven ran 399 tests with 0 failures, 0 errors, and 0 skips. The full suite includes the corrected `ApiExceptionTest` assertion against the canonical public-registration message and `ServiceClientCredentialsIntegrationTests` in the explicit built-in-auth/resource-server/service-auth mode with a test-only internal HMAC key. Integration tests used isolated PostgreSQL 16.15 and Redis 7 Testcontainers, not the local application database. The worktree was based on HEAD `efffa492df10fe961a80462dfceb768c89e0deaa` and contained uncommitted changes, including the two corrected test files and setup scripts; this pass is therefore not pinned to a clean commit. This is cross-cutting regression evidence, not proof that every feature or installation workflow passed.

### <a id="ops-auto-009"></a>OPS-AUTO-009 — Full project regression suite on a clean source revision

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-03, `make test` ran in a clean detached Git worktree at source SHA `a0fc3bc84bd2e0cfabc6a3787ca7992b1743bf6e`. The setup/install script regression passed, then Maven `clean test` completed with 404 tests, 0 failures, 0 errors, and 0 skips (`BUILD SUCCESS`, finished at 15:09:17 +07:00). The worktree was isolated from the user's primary checkout. Integration dependencies were supplied by the test suite's Testcontainers; this run does not cover live external providers, production deployment, or every feature path. This clean-checkout regression is new evidence and does not retroactively pin the manual observations in [`OPS-MAN-008`](functional-operational-manual-evidence.md#ops-man-008) through [`OPS-MAN-014`](functional-operational-manual-evidence.md#ops-man-014).

### <a id="ops-auto-010"></a>OPS-AUTO-010 — Purpose-specific email copy for MFA enrollment and sign-in OTP

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

`bash scripts/maven.sh -Dtest=EmailNotificationServiceTests,EmailVerificationIntegrationTests test` passed on 2026-12-03: 20 tests, 0 failures, 0 errors, 0 skipped (8 unit tests and 12 integration tests). Unit assertions cover distinct enrollment/sign-in subjects and instructions, the enrollment-only warning that the code cannot sign in, and sign-in email routing. The integration run also includes `EmailVerificationIntegrationTests.emailMfaRequiresVerificationBeforeIssuingTokensAndConsumesChallenge`: it rejects a wrong code, accepts the correct code and issues access/refresh tokens with the `pwd,otp` authentication methods, then rejects replay of the consumed challenge. Challenge-expiry and maximum-attempt behavior are not covered by this run. Integration email delivery uses the test recording implementation and PostgreSQL/Redis test services; no live SMTP provider was exercised. The source/test worktree had uncommitted changes, so this result is not pinned to a clean SHA.

### <a id="ops-auto-011"></a>OPS-AUTO-011 — WebAuthn option persistence and reconstruction

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-03, reran `mvn -Dtest=WebAuthnOptionsJsonParserTests,EmailVerificationIntegrationTests#passkeyEnrollmentEndpointReturnsWebAuthnCreationOptions,MfaServiceTests test`: 4 tests, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The tested source is pinned by Git base `HEAD` `883684107db7e539ccc61a8851961e24def666dc` plus source/test/build snapshot SHA-256 `dc0e40ab4eeb2fafbfefd7a2e22c20b966972802dd096fa0a87cd248950e9136` (290 files under `src/main`, `src/test`, `.mvn`, plus `pom.xml`, `mvnw`, and `scripts/maven.sh`). This is an immutable working-tree fingerprint, not a Git commit SHA; local source changes were uncommitted. Exact runtime/toolchain details and a retained raw test report are not recorded, so the evidence is source-pinned but incomplete. Coverage includes option parsing, enrollment-option persistence, and a focused MFA service test; it does not perform a cryptographic browser ceremony.

### <a id="ops-auto-012"></a>OPS-AUTO-012 — PostgreSQL regression for MFA preferred-method transition and disable

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

Two focused PostgreSQL integration cases in `EmailVerificationIntegrationTests` were reported passed after the fix: `changingPreferredMfaPromotesSelectedMethodWithoutViolatingUniqueness` and `disablingPreferredMfaPromotesTheRemainingMethodWithoutViolatingUniqueness`. They exercise switching preference from WebAuthn to Email OTP and disabling preferred Email OTP so WebAuthn becomes preferred, under the unique-preference constraint. Both test methods are present in [`0bd4836`](https://github.com/elsyahtech/javara/commit/0bd483604cdfa9dfd0289ef6b04125e5ec183021); this identifies the committed regression coverage, not a proven SHA for the test execution. The exact Maven invocation and raw report were not retained. This is focused regression evidence, not complete MFA coverage.

### <a id="ops-auto-013"></a>OPS-AUTO-013 — Wrong bootstrap password is denied without session issuance

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-04, `bash scripts/maven.sh -Dtest=SecurityAuthorizationIntegrationTests#wrongBootstrapPasswordIsDeniedWithoutCreatingSession test` passed: 1 test, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The integration test provisions an ADMIN through `BootstrapAdminService`, submits an incorrect password to `POST /api/v1/auth/login`, asserts `401`, and verifies that no refresh token or session row was persisted. Source is identified by Git base `HEAD` `5c9ed2575d3cd8f1dbbd6e09ddaf655582b7c367` plus SHA-256 `c3906d156a193327129100a186f5f66ffb4e4a93f7405abac382cdc142f38e71` for `SecurityAuthorizationIntegrationTests.java`; at execution, this was the only tracked modified file. Runtime: Maven 3.10.1, Eclipse Temurin Java 25.0.5, and PostgreSQL/Redis Testcontainers. This is focused integration evidence, not a local application run or a complete ASVS AUTH-06 assessment; no ASVS status is claimed.

### <a id="ops-auto-014"></a>OPS-AUTO-014 — Full regression suite including inactive-user role assignment behavior

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

On 2026-12-04, the user reported `make test` passing 416 tests with 0 failures, errors, or skips; `make build` also completed successfully. `SecurityAuthorizationIntegrationTests#inactiveUserRoleResponsesShowAssignmentsWithoutGrantingEffectiveAuthorities` verifies that an inactive account retains an assigned role in administrative responses, receives no effective authorities, an unauthorized USER role update is denied, and the role audit records the after-state. The built/runtime JAR SHA-256 was `d4bc4a7234db7e153ba55fb5febfa651780fd9f15d053f7b47b5db421e9913fa`; the source worktree was based on Git `HEAD` `ee1c8a5c54b4688fdb4b7906b7d927af7633da9e` with uncommitted changes, and no separate test-source snapshot hash was captured. Runtime: Temurin OpenJDK `25.0.5+8`. This records the reported test/build outcomes, not a clean-commit-pinned run or a formal ASVS assessment.

### <a id="ops-auto-015"></a>OPS-AUTO-015 — Role assignment lifecycle for inactive, suspended, and soft-deleted users

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

The focused command `./mvnw -Dtest=SecurityAuthorizationIntegrationTests,UserControllerTests test` passed 41 tests with 0 failures, errors, or skips. The regression verifies that inactive accounts retain visible assignments without effective authorities; suspended memberships and soft-deleted users receive `404` for role reads and replacements; rejected replacements do not mutate the stored assignment; reactivation restores visibility; and successful user deletion omits the role list from its response. Source was based on Git `HEAD` `0f1c22edfa974ee63f3d13cb55b66c90c85192b9` with uncommitted changes, so the run is not pinned to a clean commit. This is focused regression evidence, not a full permission matrix or a manual JAR retest.

### <a id="ops-auto-016"></a>OPS-AUTO-016 — Elevated role assignment, reactivation, and session invalidation

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `unpinned` |

The focused command `./mvnw -Dtest=SecurityAuthorizationIntegrationTests,UserControllerTests test` passed 42 tests with 0 failures, errors, or skips. The regression assigns an active custom `users:read` role and then `ADMIN` while the target account is inactive, verifies assignments are visible but effective roles remain empty, and confirms the latest assignment becomes effective after reactivation. Access and refresh credentials issued before each deactivation remain rejected after reactivation; fresh authentication receives the updated authority. Source was based on Git `HEAD` `0f1c22edfa974ee63f3d13cb55b66c90c85192b9` with uncommitted changes, so the run is not pinned to a clean commit. This is focused regression evidence, not a full permission matrix or manual JAR retest.

### <a id="ops-auto-017"></a>OPS-AUTO-017 — Wrong-password login unit checks and token-issuance guard

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 16:35:57 +07:00, `bash scripts/maven.sh '-Dtest=UserServiceTests#loginRejectsUnknownEmailAndWrongPasswordWithSameResult,AuthServiceTests#failedLoginDoesNotIssueTokens' test` passed 2 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `UserServiceTests` executes the real `UserService.login` logic with a mocked repository and verifies a wrong password returns the generic `401` result without mutating the user. `AuthServiceTests` supplies an unauthorized result from a mocked `UserService` and verifies `AuthService` does not save a refresh token. Source: Git SHA `e776be6c17622122fc4825ddb8acc3d3674f7772`; no source or build-input files were modified during this run. Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`, Maven `3.10.1`. These unit tests cover the shared local-login failure path, not bootstrap provisioning, the HTTP endpoint, or persisted database session rows; those integration behaviors are recorded separately in [`OPS-AUTO-013`](functional-operational-automated-evidence.md#ops-auto-013). Maven emitted metadata lookup `401` warnings for optional private feeds; dependency resolution, compilation, and both tests completed successfully.

### <a id="ops-auto-018"></a>OPS-AUTO-018 — Bootstrap administrator login and new-session notification unit checks

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 17:10:20 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminServiceTests#createsInitialAdminWhenEmailIsUnused+existingAdminMakesBootstrapIdempotent,UserServiceTests#loginReturnsUserWhenCredentialsAreValid,AuthServiceTests#bootstrapAdminLoginIssuesTokensAndSendsNewSessionNotice,EmailNotificationServiceTests#publishesSecurityNoticeForEachNewSession' test` passed 5 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminServiceTests` verifies creation of an initial administrator with the `ADMIN` role and idempotent handling of an existing administrator. `UserServiceTests` exercises the real successful local-login logic with a mocked repository. `AuthServiceTests` verifies that a successful login for the bootstrap administrator returns access/refresh tokens and requests a new-session notice. `EmailNotificationServiceTests` verifies the resulting notice event type and content. Source: Git base `e776be6c17622122fc4825ddb8acc3d3674f7772`; the only source-tree change for this run was `AuthServiceTests.java`, SHA-256 `adb35d8a33b1566b43f16379e350ec7769c1c562e970e32ea066b3edf6f1f406`; no application or build-input files changed. Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`, Maven `3.10.1`. The unit tests use mocked repositories/services and do not exercise the HTTP endpoint, database bootstrap persistence, or SMTP delivery; local email receipt is separately recorded in [`OPS-MAN-008`](functional-operational-manual-evidence.md#ops-man-008).

### <a id="ops-auto-019"></a>OPS-AUTO-019 — Disabled bootstrap configuration and existing-admin idempotency unit checks

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 17:29:16 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminInitializerTests,BootstrapAdminServiceTests#existingAdminMakesBootstrapIdempotent' test` passed 2 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminInitializerTests.disabledBootstrapWithoutPasswordDoesNotProvisionAnAdministrator` starts a lightweight Spring context with bootstrap disabled and no password property; it verifies the bound password is absent, the initializer bean is not created, and the bootstrap service is not called. `BootstrapAdminServiceTests.existingAdminMakesBootstrapIdempotent` verifies that rerunning the provisioning service does not save or overwrite an existing administrator. Source: Git base `e776be6c17622122fc4825ddb8acc3d3674f7772`; working-tree test-source fingerprints are `BootstrapAdminInitializerTests.java` SHA-256 `3b0dedcb0107dbdff11e04a1a467edfc987b22dabacc66a22df9327ebb5ae599` and `AuthServiceTests.java` SHA-256 `adb35d8a33b1566b43f16379e350ec7769c1c562e970e32ea066b3edf6f1f406`; no application or build-input files changed. Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`, Maven `3.10.1`. Maven emitted metadata lookup `401` warnings for optional private feeds, but dependency resolution, compilation, and both tests completed successfully. The unit scope is covered; these tests do not edit or inspect the external `config/application.yml` file or verify persisted database state across an application restart, which belong to manual/integration scope.

### <a id="ops-auto-020"></a>OPS-AUTO-020 — Disabled bootstrap restart preserves existing administrator integration test

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 from approximately 17:57 to 18:00 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminInitializerIntegrationTests' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminInitializerIntegrationTests.disabledBootstrapWithoutPasswordPreservesExistingAdminAcrossRestart` creates a disposable ADMIN in the real Testcontainers PostgreSQL database using `BootstrapAdminService`, captures its persisted state, then starts a second JAVARA application context against the same PostgreSQL/Redis test services with bootstrap disabled and no password property. It verifies the initializer is absent, the bound password is null, only one matching account remains, and the existing account's identity, password hash, flags, timestamps, role assignments, and platform-admin state are unchanged. Test data is removed afterward. Runtime: macOS, Eclipse Temurin OpenJDK `25.0.5+8`; PostgreSQL Testcontainer `16.15`, Redis `7-alpine`, Flyway schema version 17. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; the test-source fingerprints are `BootstrapAdminInitializerIntegrationTests.java` SHA-256 `0df800a3016e9da5e53263d4c22059610f6f5302fbfc43097f1f5730497cab7e`, `BootstrapAdminInitializerTests.java` SHA-256 `3b0dedcb0107dbdff11e04a1a467edfc987b22dabacc66a22df9327ebb5ae599`, and `AuthServiceTests.java` SHA-256 `adb35d8a33b1566b43f16379e350ec7769c1c562e970e32ea066b3edf6f1f406`; no application or build-input files changed. Maven reported optional private-feed metadata `401` warnings; compilation and the test completed successfully. A Tomcat acceptor logged `AsynchronousCloseException` during the second context's expected shutdown; the test assertions passed and Maven exited successfully. This integration run uses disposable test services; it does not access the local `config/application.yml` or application database.

### <a id="ops-auto-021"></a>OPS-AUTO-021 — Bootstrap administrator login and new-session notice integration test

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 from approximately 18:28 to 18:30 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminLoginIntegrationTests' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminLoginIntegrationTests.bootstrapAdminCanLoginAsAdminAndSendsNewSessionNotice` starts the full Spring Boot application against disposable PostgreSQL/Redis Testcontainers with bootstrap enabled and a password/email generated at runtime. The real initializer provisions the ADMIN; correct credentials sent through `POST /api/v1/auth/login` return HTTP `200`, the response identifies role `ADMIN`, tokens are issued, and the access token reads the administrator's session list successfully. The real notification service and transactional email listener are exercised; the test verifies the new-session recipient, subject, and message through a mocked `EmailDelivery`, so it does not make an SMTP connection. Test-created account/session data is cleaned up, and no credentials, token values, or raw response body are retained. Actual local SMTP receipt is separately recorded in [`OPS-MAN-008`](functional-operational-manual-evidence.md#ops-man-008). Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`; PostgreSQL Testcontainer `16.15`, Redis `7-alpine`, Flyway schema version 17. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; the test-source fingerprints are `BootstrapAdminLoginIntegrationTests.java` SHA-256 `b3722d4cb0bb24c42beb2439e7ce37580bdb34fa45caffae9918bd14f78b6f83`, `BootstrapAdminInitializerIntegrationTests.java` SHA-256 `0df800a3016e9da5e53263d4c22059610f6f5302fbfc43097f1f5730497cab7e`, `BootstrapAdminInitializerTests.java` SHA-256 `3b0dedcb0107dbdff11e04a1a467edfc987b22dabacc66a22df9327ebb5ae599`, and `AuthServiceTests.java` SHA-256 `adb35d8a33b1566b43f16379e350ec7769c1c562e970e32ea066b3edf6f1f406`; no application or build-input files changed. Maven reported optional private-feed metadata `401` warnings, but compilation and the test completed successfully.

### <a id="ops-auto-022"></a>OPS-AUTO-022 — Disabled bootstrap file configuration survives application-context restart

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 from approximately 19:04 to 19:06 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminInitializerIntegrationTests' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminInitializerIntegrationTests.disabledBootstrapConfigurationRemainsEffectiveAcrossFileBackedRestarts` creates a disposable ADMIN in the Testcontainers PostgreSQL database, then writes a temporary external YAML configuration containing `app.security.bootstrap-admin.enabled=false` and the test email, with no password property. It starts two full Spring Boot application contexts sequentially against the same PostgreSQL/Redis services, each with `spring.config.location` pointing to the classpath defaults and the same temporary file. After each startup, the test verifies the application started, the email was loaded from the file, bootstrap is disabled, the password property is absent, and no `BootstrapAdminInitializer` bean was created. It also checks that the file's contents are byte-for-byte unchanged between and after context startups, and that the existing ADMIN's identity, password hash, flags, timestamps, role assignments, and platform-admin state remain unchanged, with exactly one account for the email. Test data and the temporary file are removed afterward. The test simulates application restart with successive contexts, not an OS process restart; the user's `config/application.yml` is not read or modified. Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`; PostgreSQL Testcontainer `16.15`, Redis `7-alpine`, Flyway schema version 17. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `BootstrapAdminInitializerIntegrationTests.java` SHA-256 `3559bd7a9c4a5171ea435db1f423b037491abf64e0f6e015dd159948c6508012`; no application or build-input files changed. Maven reported optional private-feed metadata `401` warnings, but compilation and the test completed successfully. Tomcat logged `AsynchronousCloseException` from each context's acceptor during expected graceful shutdown; the test assertions passed and Maven exited successfully.

### <a id="ops-auto-023"></a>OPS-AUTO-023 — Unauthenticated API entry-point unit test

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 20:41:50 +07:00, the original `bash scripts/maven.sh '-Dtest=ApiAuthenticationEntryPointTests' test` passed 1 test. On 2026-12-07 at 01:09:36 +07:00, the expanded `./mvnw -Dtest=ApiAuthenticationEntryPointTests test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `ApiAuthenticationEntryPointTests.writesUnauthorizedApiResponseForUnauthenticatedRequest` directly invokes JAVARA's `ApiAuthenticationEntryPoint` against representative protected paths (`GET /api/v1/auth/sessions`, `/api/v1/users/me`, and `/api/v1/roles`) with a real Jackson `ObjectMapper`. It verifies HTTP `401`, `application/json`, `httpCode=401`, `success=false`, the documented `"Authentication is required"` error, and omission of the `message` field for each path. This unit scope tests the custom authentication-failure response contract across representative protected API paths only; Spring route matching and persisted state remain covered by `OPS-AUTO-024`, while SMTP is not used. Runtime: local JUnit process on macOS, Eclipse Temurin OpenJDK `25.0.5+8`; no database used. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; current `ApiAuthenticationEntryPointTests.java` SHA-256 `3f56792d5daac5a797141130cd3af3557cb43c13c67f50bc4c565012f944d80e`; no application or build-input files changed. Maven emitted optional private-feed metadata `401` warnings; compilation and the test completed successfully.

### <a id="ops-auto-024"></a>OPS-AUTO-024 — Unauthenticated protected-route integration test

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06, `bash scripts/maven.sh '-Dtest=SecurityAuthorizationIntegrationTests#unauthenticatedRequestToProtectedSessionListIsDeniedWithoutChangingSessionState' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `SecurityAuthorizationIntegrationTests.unauthenticatedRequestToProtectedSessionListIsDeniedWithoutChangingSessionState` starts the Spring Boot application and exercises the real Spring Security filter chain and `GET /api/v1/auth/sessions` through MockMvc without an Authorization header. It verifies HTTP `401`, `httpCode=401`, `success=false`, and `"Authentication is required"`. Before and after the request, the test compares all persisted session fields and refresh-token fields in PostgreSQL; both tables remain unchanged. The request creates no account/session/token and does not update or revoke an existing session/token. Runtime: macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`, disposable PostgreSQL/Redis Testcontainers; no SMTP used. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `c781aba09cf70cfa7b43f56de1ae9c459a23948708852855adb4f57288ddbd88`; no application or build-input files changed. The automated test validates the representative protected session-list route, not every protected route.

### <a id="ops-auto-025"></a>OPS-AUTO-025 — Role-audit method authorization unit tests

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 21:26:52 +07:00, `bash scripts/maven.sh '-Dtest=RoleAuditControllerAuthorizationTests' test` passed 3 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `RoleAuditControllerAuthorizationTests` loads the actual `RoleAuditController` behind Spring method-security proxying with a mocked `RoleAuditService` and no database or HTTP filter chain. It verifies the `@PreAuthorize` allow paths for `roles:assign` and `platform:roles:manage`, and verifies an authenticated standard user with only `users:read` receives `AccessDeniedException` before the service is called. This covers the representative method-level allow/deny policy for `SINGLE-AUTH-007`; URL matching, JWT decoding, and end-to-end request behavior remain integration-test scope. Runtime: local JUnit/Spring context on macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`; no database or SMTP used. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `RoleAuditControllerAuthorizationTests.java` SHA-256 `ea5e4405a96006bad10fbe080cae7e4e0345e504fa251a01eb99aa4ed37ae3e2`; no production or build-input files changed. Maven reported optional private-feed metadata `401` warnings and Mockito's dynamic-agent warning; compilation and tests completed successfully.

### <a id="ops-auto-026"></a>OPS-AUTO-026 — Role-audit authorization integration test

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 21:30:20 +07:00, `bash scripts/maven.sh '-Dtest=SecurityAuthorizationIntegrationTests#tenantAndPlatformRoleAuditsAreSeparateAndCaptureStateChanges' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `SecurityAuthorizationIntegrationTests.tenantAndPlatformRoleAuditsAreSeparateAndCaptureStateChanges` runs the real Spring Security filter chain and application against disposable PostgreSQL/Redis Testcontainers. An authenticated standard USER receives HTTP `403` for tenant and platform role-audit endpoints. An ADMIN granted platform administration successfully reads the tenant role-audit endpoint with HTTP `200`; the test also verifies returned audit-event data. This directly satisfies the representative integration-level allow/deny check for `SINGLE-AUTH-007`; it does not claim exhaustive permission-matrix coverage. Runtime: local Maven/JUnit on macOS 15.8.3, Eclipse Temurin OpenJDK `25.0.5+8`; disposable database/cache only, no SMTP used. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `c781aba09cf70cfa7b43f56de1ae9c459a23948708852855adb4f57288ddbd88`; no production source or Maven build inputs were changed for this test. Maven reported optional private-feed metadata `401` warnings; compilation and the test completed successfully.

### <a id="ops-auto-027"></a>OPS-AUTO-027 — New-user sign-in and notification unit flow

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 21:40 +07:00, `bash scripts/maven.sh '-Dtest=AuthServiceTests,UserServiceTests,EmailNotificationServiceTests' test` passed 64 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `AuthServiceTests.newlyCreatedUserCanSignInAndPublishesNewSessionNotice` creates a user through the real `UserService`, signs in using that same user through `AuthService`, then captures the `NEW_SESSION` event emitted by the real `EmailNotificationService` and verifies its recipient, subject, and content. The class-wide `AuthServiceTests` run also included `loginReturnsMfaChallengeWithoutIssuingTokens` and `successfulMfaVerificationIssuesTokensWithAuthenticationMethodClaim`; these verify AuthService orchestration around challenge issuance and token claims, with `MfaService` mocked, not OTP generation/verification or challenge expiry/attempt state. The related UserService and email-notification unit suites also passed. The repository and event publisher are mocked; this verifies service logic/event generation, not persistence cleanup or SMTP delivery. No database was used, so account-data non-retention remains integration/manual scope. Runtime: local JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `AuthServiceTests.java` SHA-256 `8bb32ffabfe0fe186d4f67d8c9833bc62b6d3a1847b2d7108ebe5eb6006fa302`.

### <a id="ops-auto-028"></a>OPS-AUTO-028 — Admin-created user sign-in, notification, and cleanup integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 21:50 +07:00, `bash scripts/maven.sh '-Dtest=BootstrapAdminLoginIntegrationTests' test` passed 2 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `BootstrapAdminLoginIntegrationTests.adminCreatedUserCanSignInAndReceivesNoticeBeforeTestDataIsCleaned` uses MockMvc and the real Spring application with disposable PostgreSQL 16.15/Redis Testcontainers. It logs in as the bootstrap ADMIN, creates a test user through `POST /api/v1/users`, confirms the persisted account and USER role, signs in through `POST /api/v1/auth/login`, and verifies the new-session notice recipient, subject, and body through a mocked `EmailDelivery`. Test cleanup removes the temporary user, refresh tokens, and bootstrap account; database assertions confirm the user, session, and refresh-token rows are absent afterward. This validates application/database behavior and cleanup, not real SMTP provider delivery. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `BootstrapAdminLoginIntegrationTests.java` SHA-256 `3a2e053e63e522be48ba79e1fb6517343001fe20ed42c2d2ed106e601d92dc2f`.

### <a id="ops-auto-029"></a>OPS-AUTO-029 — User deactivation/reactivation login unit lifecycle

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-06 at 22:44 +07:00, `./mvnw -Dtest=UserServiceTests test` passed 36 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `UserServiceTests.deactivatedUserCannotLoginAndCanLoginAfterReactivation` uses the same in-memory user through the full service-level sequence: `updateUser` deactivates the account, login returns `401`, `updateUser` reactivates that account, and login then returns `200`. The repository and dependent services are mocked; this verifies service logic and state-dependent eligibility, not persistence or HTTP wiring. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `UserServiceTests.java` SHA-256 `dba8c0f4d0a84d5ada1ee3e11cce08f311e6bd5d8211bb0e2fb65b0fdc6c290d`.

### <a id="ops-auto-030"></a>OPS-AUTO-030 — User status login lifecycle HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 00:43 +07:00, `./mvnw '-Dtest=SecurityAuthorizationIntegrationTests#inactiveUserCannotLoginThroughHttpAndCanLoginAfterReactivation' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `SecurityAuthorizationIntegrationTests.inactiveUserCannotLoginThroughHttpAndCanLoginAfterReactivation` uses the real Spring Boot application and MockMvc with PostgreSQL/Redis Testcontainers. An ADMIN deactivates a test user through HTTP; that user's HTTP login returns `401`, with no session or active refresh-token row created. The ADMIN then reactivates the same account; HTTP login returns `200`, and the test verifies one session and one active refresh-token row. Test fixtures are removed by the integration class cleanup. Email delivery is disabled for this test; no SMTP behavior is asserted. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `44efdb17cffbc613be5da59d6e0654937f5f81cead6febcba75abf23f6beb2fc`.

### <a id="ops-auto-031"></a>OPS-AUTO-031 — Self-service email-change unit flow

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 00:50 +07:00, `./mvnw -Dtest=UserServiceTests,EmailVerificationServiceTests test` passed 49 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The existing `UserServiceTests.sharedSelfServiceRegistrationUsesTenantIdentityAndRequiresEmailVerification` and `EmailVerificationServiceTests.verificationConsumesTokenAndMarksUserVerified` cover registration and address verification. The added `UserServiceTests.requestEmailChangeRequiresCurrentPassword` and `UserServiceTests.requestEmailChangeKeepsCurrentEmailUntilConfirmation` verify re-authentication, pending-address behavior, and token issuance. `EmailVerificationServiceTests.emailChangeTokenTargetsAndNotifiesTheNewAddress` verifies the `EMAIL_CHANGE` token targets the new address; `EmailVerificationServiceTests.emailChangeVerificationUpdatesAddressRevokesSessionsAndNotifiesOldAddress` verifies token consumption, address update, pending-address clearing, delegated session revocation, and notice to the old address. These are service-level unit cases, not a single end-to-end account run. Repositories, email delivery, and session-revocation collaborators are mocked, so this does not establish database persistence, HTTP wiring, or SMTP delivery. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `UserServiceTests.java` SHA-256 `0ebdf786287f5117d60e9117ec7b34af2432cc0a4e8c38d925c5e3cf14ba4b8c`; `EmailVerificationServiceTests.java` SHA-256 `b51000e1a09d33e7a174fa47166392ab83c84ae85f2f54a602176a1acfadbfd2`.

### <a id="ops-auto-032"></a>OPS-AUTO-032 — Registration and email-change lifecycle HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07, `./mvnw '-Dtest=EmailVerificationIntegrationTests#registrationVerificationAndEmailChangeRevokeTheOriginalSession' test` passed 1 test: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The test runs the same disposable account through HTTP registration, rejects login before address verification, verifies the registration token, logs in, requests self-service email change, and confirms the new-address token. It verifies the old address remains current while the change is pending, then verifies the address swap, cleared pending address, old-address notice, denial of login using the old email, and revocation of the previous session/refresh token. Login with the new email succeeds and creates a new active refresh token. PostgreSQL/Redis use Testcontainers; email delivery is captured by a recording test implementation, not SMTP. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `EmailVerificationIntegrationTests.java` SHA-256 `dc4526b2de0e3ecd339a5caf36de6ca27d541e6c789f1fb479de86be5992c8cd`.

### <a id="ops-auto-033"></a>OPS-AUTO-033 — Password lifecycle unit coverage

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 01:14:48 +07:00, `./mvnw -Dtest=UserServiceTests,PasswordResetServiceTests test` passed 40 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `UserServiceTests.changePasswordRequiresCurrentPasswordAndRevokesSessions` verifies successful password replacement, rejection of the old credential, both session/refresh-token revocation calls, persistence, password-change notification, and suspicious-authentication security-change handling. Related cases verify incorrect re-authentication, reuse of the current password, previously compromised passwords, and configured password-policy rejection without mutation or revocation. `PasswordResetServiceTests` verifies one-time reset success changes the hash, consumes the token, resets account flags, revokes all sessions, records the recovery audit, resets risk state, and sends the security notification; it also verifies an invalid reset token performs no mutation or revocation. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `UserServiceTests.java` SHA-256 `aa62aaae19be3ee3751ec92b0f831b12c4bc4db614b82fa24ee791aa17bd90b3`; `PasswordResetServiceTests.java` SHA-256 `45f3f774e839d2a98630cebe8fe96aae05fd304db886f74d914015dac6609052`. Hash upgrade remains separately covered by `loginUpgradesLegacyPasswordHashAfterSuccessfulAuthentication`; reset transport and persistence remain integration/manual scope.

### <a id="ops-auto-034"></a>OPS-AUTO-034 — Password lifecycle HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 01:20:14 +07:00, a targeted Maven run passed 3 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `SecurityAuthorizationIntegrationTests.userMustReauthenticateToChangePasswordAndAllExistingSessionsAreRevoked` verifies unauthenticated and incorrect-password HTTP requests are denied, successful password change is accepted, the prior session becomes unauthorized, old-password login fails, and new-password login succeeds. `EmailVerificationIntegrationTests.emergencyPasswordRandomizationLocksAccountUntilSupportAuthorizedRecovery` verifies emergency invalidation, support-authorized recovery, policy rejection, token replay rejection, old-password denial, new-password success, and prior-session revocation. `EmailVerificationIntegrationTests.userInitiatedPasswordResetKeepsSessionsUntilUserCompletesReset` verifies the reset request leaves the existing session usable until completion, then rejects that session and the old password and accepts the new password. PostgreSQL/Redis use Testcontainers and email delivery is mocked. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `44efdb17cffbc613be5da59d6e0654937f5f81cead6febcba75abf23f6beb2fc`; `EmailVerificationIntegrationTests.java` SHA-256 `dc4526b2de0e3ecd339a5caf36de6ca27d541e6c789f1fb479de86be5992c8cd`.

### <a id="ops-auto-035"></a>OPS-AUTO-035 — Password reset same-origin CORS form fix

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07, `CorsModuleConfigurationTests` passed 5 tests and `EmailVerificationIntegrationTests#userInitiatedPasswordResetKeepsSessionsUntilUserCompletesReset` passed 1 integration test. The unit cases verify same-origin browser navigation with an opaque `Origin: null` bypasses CORS enforcement for the password-reset form, while cross-site opaque-origin navigation remains subject to CORS. The integration test submits the password-reset form with same-origin Fetch metadata and verifies successful completion, old-session rejection, old-password denial, and new-password login. A clean `make build`/`mvn clean package` run then passed 443 tests with 0 failures, 0 errors, or skips and produced the executable JAR. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; CORS source SHA-256 `449c3f8a3ced17a4224c86c7367055bb0db3d24ad6fb9b09f63090ee94e0814d`; CORS test SHA-256 `50af4e3e026861b5d2a40a6bfcd37d9cef5e48c4b58136b4a1204ad669cafda6`; integration test SHA-256 `1fe8f8cbf6db81b96b069e92e909b1064915bbf40d3fe2bba2ea87f4d673beb0`; rebuilt JAR SHA-256 `efe66c1efd59332350781478143382a8a4bcdfea6b3d8987eb8b8886b107aec0`.

### <a id="ops-auto-036"></a>OPS-AUTO-036 — Session lifecycle unit coverage

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 02:05:57 +07:00, `./mvnw -Dtest=SessionManagementServiceTests,SessionTokenValidatorTests,AuthServiceTests test` passed 29 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `SessionManagementServiceTests` verifies active-session listing and current-session marking, self-termination and terminate-all reauthentication, incorrect-password denial, and target/administrator termination revocation. `SessionTokenValidatorTests` verifies active-session validation and rejection of missing-session, expired, revoked, or idle-deadline sessions. `AuthServiceTests` covers refresh rotation and absolute session expiry, replayed-refresh revocation of active tokens, and logout revocation for both active and already-rotated refresh tokens. This unit scope does not execute the HTTP filter chain or persistence, which remain integration/manual scope. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SessionManagementServiceTests.java` SHA-256 `aa23c2259e7556fd605a769282fea453262964595066e755a01657ea5d87ef97`; `SessionTokenValidatorTests.java` SHA-256 `7d14c78d82e4ff3e0f2c95617302aa76957b0305c96d346ec08e773bbeb6b92c`; `AuthServiceTests.java` SHA-256 `8bb32ffabfe0fe186d4f67d8c9833bc62b6d3a1847b2d7108ebe5eb6006fa302`.

### <a id="ops-auto-037"></a>OPS-AUTO-037 — Session termination and refresh replay HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 02:10:29 +07:00, `./mvnw '-Dtest=SecurityAuthorizationIntegrationTests#terminateAllRequiresReauthenticationAndRevokesEverySession+replayedRefreshTokenRevokesSessionAndReplacementToken' test` passed 2 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `terminateAllRequiresReauthenticationAndRevokesEverySession` verifies wrong-password termination is denied and leaves both sessions usable, while successful terminate-all revokes both access sessions and leaves no active refresh tokens. `replayedRefreshTokenRevokesSessionAndReplacementToken` verifies successful first rotation, HTTP `401` replay of the consumed refresh token, and denial of both original and replacement access tokens, with no active refresh tokens remaining. PostgreSQL/Redis use Testcontainers and the real Spring Security filter chain. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `52d94558c19a5f5ef3deea45945037454dcb907a8fd477b3cc71595369fe4720`.

### <a id="ops-auto-038"></a>OPS-AUTO-038 — Role management and audit unit coverage

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 02:15:20 +07:00, `./mvnw -Dtest=RoleAuditControllerAuthorizationTests,UserRoleControllerAuthorizationTests,UserRoleServiceTests test` passed 13 tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `RoleAuditControllerAuthorizationTests` verifies role-audit authority allow/deny and valid/out-of-range pagination parameters. `UserRoleControllerAuthorizationTests` verifies `roles:assign` permits role replacement and a standard USER is denied before the service is called. `UserRoleServiceTests` verifies role/permission authority resolution and Redis/PostgreSQL fallback/fail-closed behavior. This unit scope is representative method/controller coverage; persisted role assignments, inactive/suspended/deleted mutation eligibility, audit rows, and full role/permission matrices remain integration scope. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `RoleAuditControllerAuthorizationTests.java` SHA-256 `dff1a82155516e8b3afa939f960daeb6e9334bd7b12955caa02a5b2995ffc29d`; `UserRoleControllerAuthorizationTests.java` SHA-256 `0fc81611abc47b71e94e4629112462fac126587dd5a8bc235ce6749f29e8e0e0`; `UserRoleServiceTests.java` SHA-256 `766a249e85485db2b190985fd708225d3906afa3270b3690dd8ec8e63b702a3c`.

### <a id="ops-auto-039"></a>OPS-AUTO-039 — Role management and audit HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 02:19:57 +07:00, a targeted integration run passed 10 tests: 6 `SecurityAuthorizationIntegrationTests`, 1 soft-deletion configuration test, and 3 `RoleDeletionIntegrationTests`, with 0 failures, 0 errors, and 0 skipped (`BUILD SUCCESS`). Coverage includes live JWT authority refresh after database role changes, USER/ADMIN role-management boundaries, inactive-user role assignment visibility without effective authorities, elevated-role assignment across reactivation, inactive/suspended/soft-deleted target eligibility, tenant/platform audit separation and audit before/after states, role CRUD/catalog behavior, SOFT/HARD deletion, invalid pagination, and role-assignment/deletion serialization races. PostgreSQL/Redis use Testcontainers and the real Spring filter chain. Runtime: local Maven/JUnit on macOS, Eclipse Temurin OpenJDK `25.0.5+8`. Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772`; `SecurityAuthorizationIntegrationTests.java` SHA-256 `52d94558c19a5f5ef3deea45945037454dcb907a8fd477b3cc71595369fe4720`; `RoleDeletionIntegrationTests.java` SHA-256 `fe683209367768dac435b8c35e36c350cfc220ad63ea1b6ad72fca30a68fed3f`; `SoftRoleDeletionConfigurationIntegrationTests.java` SHA-256 `8a4b942c0b3a4eb27b2f0a0b8012f69d420333ee3280c51f16bad57719b821f6`.

### <a id="ops-auto-040"></a>OPS-AUTO-040 — Service-client list unit and HTTP integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 03:32:19 +07:00, `./mvnw -Dtest=ServiceClientControllerAuthorizationTests test` passed 3 unit tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The tests verify that `service-clients:manage` can list summaries, a standard USER is denied before service access, pagination metadata is returned, and negative pages, zero sizes, or sizes above 100 are rejected without calling the service.

On 2026-12-07 at 03:33:36 +07:00, `./mvnw -Dtest=ServiceClientCredentialsIntegrationTests test` passed 3 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The HTTP/database flow verifies unauthenticated and USER denial, ADMIN listing of the newly provisioned client, pagination metadata and scopes, absence of camelCase and snake_case secret fields, and transition from `ACTIVE` to `REVOKED` after revocation. The same suite continues to cover provisioning, scope restrictions, rotation, token issuance, and rejection after revocation. PostgreSQL/Redis use Testcontainers and the real Spring filter chain. An earlier attempt ended during Spring test configuration discovery before assertions ran; the final rerun completed successfully.

Runtime: local Maven/JUnit on macOS, OpenJDK `25.0.5` (Temurin). Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772` (base only; worktree contains other changes). `ServiceClientController.java` SHA-256 `dbd81498403a0195ebea20d59e0dad03e21e6ec64ed358408b653f72bd10afbb`; `ServiceClientService.java` SHA-256 `65a5aa26ad93fe53ae5bba59ff4bbd2b25ce719316ea08d9cc666ed0c7718967`; `ServiceClientSummaryResponse.java` SHA-256 `e78ec53fe30fcfb4b402c0d86a76f36f6f6adba0925b69e29018b9d652a45657`; `ServiceClientControllerAuthorizationTests.java` SHA-256 `68c660b0dfda9cb3933a95af870a4cdab108bfb2ea881e7ce62422a854c99ef3`; `ServiceClientCredentialsIntegrationTests.java` SHA-256 `9bd7faeb069a1408c702018b85100957b17f2e9d04aed94f7f815159bcf076bc`.

### <a id="ops-auto-041"></a>OPS-AUTO-041 — Service-client metadata update and token invalidation

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 04:00:37 +07:00, `./mvnw -Dtest=ServiceClientControllerAuthorizationTests,ServiceClientServiceTests,ServiceClientTokenRevisionTests,JwtPropertiesTests,ServiceClientCredentialsIntegrationTests test` passed 17 unit tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). Coverage includes `service-clients:manage` allow and USER denial for PUT, name-only updates retaining scopes/revision, scope changes preserving the stored secret while incrementing revision, allowlist rejection, unknown-client `404`, revoked-client updates retaining revoked status, rotation rejection for revoked clients, revision matching/legacy-token behavior, and reservation of the JWT revision claim.

The same run passed 3 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). Against PostgreSQL/Redis Testcontainers and the real HTTP/JWT validation chain, the test changes a client from `service.read` to `service.write`, confirms the secret remains usable, verifies an already-issued token is rejected with `401` by JAVARA, and verifies a new token carries the current revision and authenticates. It also checks unauthenticated/USER denials and that an unallowed-scope update returns `400` without changing the client. An initial run exposed that the OAuth client-settings type validator rejects a `Long`; the revision is stored as a numeric string, and the final run passed.

Immediate invalidation is limited to APIs using JAVARA's current client-revision validation. Independent downstream resource servers that only verify JWT signatures may accept already-issued tokens until expiry. Existing clients without a stored revision remain at revision zero until their scopes change. Update, rotate, and revoke lock the registered-client row in the transaction so concurrent mutations cannot overwrite one another's state. Runtime: local Maven/JUnit on macOS, OpenJDK `25.0.5` (Temurin). Source base: Git `e776be6c17622122fc4825ddb8acc3d3674f7772` (base only; worktree contains other changes). `ServiceClientController.java` SHA-256 `69f07ed8fbc259b78ec11f1ff490e8e19a1b33ff19e278c233b7ef38ff40f29a`; `ServiceClientService.java` SHA-256 `7cbde8d8480bb3d7591a50a08ed876dc1b2313b164bc424bb6e8990293c501a3`; `UpdateServiceClientRequest.java` SHA-256 `5e4053930d5f77a34299909e000626bfcbeffea03313baa91882925264bf5cab`; `ServiceClientTokenRevision.java` SHA-256 `815f39be67b687cc4f51a99e2eaef8ca4c8fb03601bfb36f78046580d373dc7d`; `ServiceAuthorizationServerConfiguration.java` SHA-256 `6e297e1df5bd4b726e94a5bc5124263412891b6014f32cfd270bec413d543892`; `JwtTokenConfiguration.java` SHA-256 `95af89d00bbbddb5b71461578fca950d01b706f68e167e6b93170e3b3bf7bbfa`; `JwtProperties.java` SHA-256 `496106471b57591d768097c79214a07eac5013b4b75a9abe9c101eb7628a66da`; `ServiceClientControllerAuthorizationTests.java` SHA-256 `7c18ee5b9f23814e83cc52f87d8af358ecb59b4afcae14c4b508c491b104196c`; `ServiceClientServiceTests.java` SHA-256 `6a801171de7db828547becf1aba766961b0e37575bcaa673919f46cdac613d01`; `ServiceClientTokenRevisionTests.java` SHA-256 `cd9b18a086e608db48a6e89e8b75e218d77580a3e201900d3e8bc9787aa8d45e`; `JwtPropertiesTests.java` SHA-256 `23351e1c08c4d31f436d7d7fb24bdfe7c9ff157e7d4989685fbb98a809788302`; `ServiceClientCredentialsIntegrationTests.java` SHA-256 `9a869339830f767c84e862088ba3d8bdb68db9d39ec9ea72ae66f78af4b96c40`.

### <a id="ops-auto-042"></a>OPS-AUTO-042 — Email OTP challenge lifecycle unit coverage

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 22:16:22 +07:00, `./mvnw -Dtest=MfaServiceTests test` passed 4 unit tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The tests invoke the real `MfaService` with repositories and delivery collaborators mocked. They verify OTP challenge issuance and successful verification using the delivered code, including challenge consumption; rejection at the exact expiry boundary without incrementing attempts; challenge consumption at the maximum failed-attempt count and rejection of a subsequent attempt; and publication of a recovery-required event when phishing-resistant step-up has no enrolled authenticator. Full email-enrollment verification and completion of an account-recovery workflow are not covered by this unit run.

Runtime: local Maven/JUnit on macOS, Eclipse Temurin `25.0.5+8`. Source base: Git `a11faf7c03e6ce9251fcbc59aa495c0dc37acace`; `MfaService.java` SHA-256 `f30e926eedd292d6d5d912e1c5b11dde6a1c73b0cc9f8cf201bdd2217cffdb4e`; `MfaServiceTests.java` SHA-256 `e7fb82a62a817f5dc49ed9208434eeaf13c821f53f0cbe9fbba49a50ab1af016`.

### <a id="ops-auto-043"></a>OPS-AUTO-043 — Email OTP enrollment, verification, and lifecycle regressions

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 23:02:27 +07:00, `./mvnw -Dtest=MfaServiceTests,EmailVerificationIntegrationTests test` passed 7 unit tests and 19 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). Direct `MfaService` unit tests cover Email OTP challenge issuance and successful login verification, enrollment challenge issuance and successful enrollment verification, preferred-method change and disable, expiry-boundary rejection, maximum-attempt consumption, and publication of the recovery-required event.

The integration suite uses Spring Boot/MockMvc with disposable PostgreSQL/Redis Testcontainers and recording email delivery. It verifies authenticated enrollment challenge issuance; a wrong enrollment code returning `401` without consuming the challenge, followed by the correct code returning `200`, enabling/preferencing `EMAIL_OTP`, consuming the challenge, and revoking the prior session; OTP sign-in invalid-ID/wrong-code/success/replay behavior through the HTTP endpoint; expiry rejection without incrementing attempts; maximum-attempt lockout through the HTTP endpoint with an isolated rate-limit key; and HTTP preference/disable routes plus persisted method state. Email is captured by a recording test delivery, not a live SMTP provider. At the time of this run, the built-in MFA recovery flows had not yet been added, so this evidence covers recovery-required event publication only. The later built-in recovery flows were exercised manually in [`OPS-MAN-089`](functional-operational-manual-evidence.md#ops-man-089); this automated run does not cover them.

Runtime: local Maven/JUnit on macOS, Eclipse Temurin `25.0.5+8`. Source base: Git `a11faf7c03e6ce9251fcbc59aa495c0dc37acace`; `MfaService.java` SHA-256 `f30e926eedd292d6d5d912e1c5b11dde6a1c73b0cc9f8cf201bdd2217cffdb4e`; `MfaServiceTests.java` SHA-256 `8f0173a18ee9d99aa7815d987deff059057ba638158972eca57b51c7c952bfe8`; `EmailVerificationIntegrationTests.java` SHA-256 `e70604dc028bdf81cdb2c134dd43ecea39d230b15f0801e83f3458250afec796`.

### <a id="ops-auto-044"></a>OPS-AUTO-044 — Email OTP enrollment over containerized SMTP

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-07 at 23:15:31 +07:00, `./mvnw -Dtest=MfaServiceTests,EmailVerificationIntegrationTests,EmailSmtpIntegrationTests test` passed 7 unit tests and 20 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The additional `EmailSmtpIntegrationTests` starts `axllent/mailpit:v1.27.8` with Testcontainers, configures Spring Mail to use its SMTP port, requests Email OTP enrollment through MockMvc, retrieves the delivered message from Mailpit, checks its recipient, purpose-specific subject/body and code, then submits that code to the HTTP verification endpoint successfully.

On 2026-12-07 at 23:49:37 +07:00, `make test` also passed the setup-script regressions and the full Maven suite: 476 tests, 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The `EmailVerificationIntegrationTests` test context sets the login threshold to 1000 while leaving rate limiting enabled, because its normal authentication flows share the suite's Redis/IP bucket; `RedisRateLimitStoreIntegrationTests` separately retains the configured threshold-1 cases and verifies actual `429` responses.

This verifies SMTP protocol delivery to the disposable Mailpit test server and the end-to-end enrollment flow; it does not verify an external SMTP provider, DNS, production TLS/authentication, or real mailbox deliverability. The existing email integration suite continues to use its recording test double. This run predates built-in account recovery and covers enrollment only. `MfaRecoveryRequiredEvent` is a separate integration signal for downstream recovery handling; it is not the built-in `MfaRecoveryService` flow.

Runtime: local Maven/JUnit on macOS, Eclipse Temurin `25.0.5+8`. Source base: Git `a11faf7c03e6ce9251fcbc59aa495c0dc37acace` (base/reference only; working tree was not clean); `EmailSmtpIntegrationTests.java` SHA-256 `2ff1b02fdb33d701f2012568579cf40512ab952ca36c0197cf3561833fb7a0df`; `EmailVerificationIntegrationTests.java` SHA-256 `4971145f8c96df42d00937f8de265fb29fcbbbe1fce24542a6f684c041162d6c`.

### <a id="ops-auto-045"></a>OPS-AUTO-045 — Built-in MFA recovery service unit tests

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-08 at 04:12:14 +07:00, `bash scripts/maven.sh -Dtest=MfaRecoveryServiceTests test` passed 13 unit tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). The tests invoke the real `MfaRecoveryService` with repositories and downstream services mocked and a fixed clock. They cover disabled-mode rejection, shared-tenancy and permission/password denial, admin-assisted reset delegation and failure handling, audit and notice creation, email-link authorization with a hashed 15-minute token and session revocation, unavailable email delivery without mutation, successful one-time link completion, and rejection of expired, consumed, malformed, or mode-disabled links without resetting factors.

The tests verify that `MfaRecoveryService` delegates factor removal and reenrollment state changes to `MfaService`; they do not replace the integration tests that verify the persisted factor/session outcomes. They do not cover the audit trail persistence implementation, every authorization boundary, or external SMTP delivery.

Runtime: local Maven/JUnit; compiled for Java 25. Source base: Git `4accb57d6e72666d5efefcc9613a1b2038b650d6` (base/reference only; working tree was not clean); `MfaRecoveryService.java` SHA-256 `ea6c56f82e7bdb3dff0a0d12b1504b74302e5d33718136b88a5f8da195bbd49d`; `MfaRecoveryServiceTests.java` SHA-256 `a83d233c29b7916381f82242d2c9b29d0fccfa1945341a79f2d6c6b3a1eb9dc7`.

### <a id="ops-auto-046"></a>OPS-AUTO-046 — Built-in MFA recovery integration tests

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-08 at approximately 04:20 +07:00, `bash scripts/maven.sh '-Dtest=EmailVerificationIntegrationTests,MfaRecoveryDisabledModeIntegrationTests' test` passed 25 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`). `EmailVerificationIntegrationTests` passed 24 cases and `MfaRecoveryDisabledModeIntegrationTests` passed 1.

The HTTP/database tests verify admin-assisted reset and email-link authorization/confirmation, persisted audit records for successful recovery actions, factor removal and required reenrollment, session revocation, expired-link rejection, and single-use/replay rejection. Denial cases verify that both admin endpoints reject a caller without `mfa-recovery:manage` (`403`) and an authorized ADMIN using an incorrect password (`401`), without changing target factors, recovery state, tokens, audit records, or active sessions. A separate Spring context with recovery mode `DISABLED` verifies both endpoints reject an ADMIN that has the permission and correct password (`403`) without changing target state; the test also confirms the permission is present before exercising the disabled-mode guard.

This run does not exercise custom-role allow behavior, external-IdP or inactive targets, shared-tenancy HTTP behavior, a production deployment, or external SMTP delivery. Those are not claimed as passed by this evidence.

Runtime: local Maven/JUnit on macOS, Eclipse Temurin `25.0.5+8`; disposable PostgreSQL and Redis test services through `PostgresRedisTestSupport`; email delivery uses the suite's recording test implementation. Git `4accb57d6e72666d5efefcc9613a1b2038b650d6` is the base/reference only; the working tree was not clean. `EmailVerificationIntegrationTests.java` SHA-256 `d357aa6d93e9cea397a919ab35f162f12a8b348ea79b09e499e3993cf8d939b2`; `MfaRecoveryDisabledModeIntegrationTests.java` SHA-256 `b3de76675934f9f718c978f4543a64482fef860010779cbb7e3bede5cdb382a7`.

### <a id="ops-auto-047"></a>OPS-AUTO-047 — Full project test suite after MFA recovery updates

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-08, the operator ran `make test`. The full suite completed with 500 tests, 0 failures, 0 errors, and 0 skipped (`BUILD SUCCESS`); total duration was 3 minutes 13 seconds, finishing at 06:10:20 +07:00. This is a local full-suite regression result, not a remote CI run or deployment test. It includes the earlier bootstrap-login rate-limit isolation fix and the current MFA recovery tests; it does not by itself establish exhaustive recovery coverage beyond the linked focused records.

Runtime: local macOS 15.8.3 x86_64, Eclipse Temurin Java `25.0.5+8`, Maven Wrapper `3.10.1` (toolchain versions captured shortly before this run). Git `HEAD` was `4accb57d6e72666d5efefcc9613a1b2038b650d6`; the worktree was dirty, with no `src/main` changes reported. The modified test sources exercised by the run are identified by their SHA-256 fingerprints: `BootstrapAdminLoginIntegrationTests.java` `9bac9356e19b0be2079aa84c7facd3af82d86e38aae9881df4d272d98803edba`; `EmailVerificationIntegrationTests.java` `d357aa6d93e9cea397a919ab35f162f12a8b348ea79b09e499e3993cf8d939b2`; `MfaRecoveryDisabledModeIntegrationTests.java` `b3de76675934f9f718c978f4543a64482fef860010779cbb7e3bede5cdb382a7`; `MfaRecoveryServiceTests.java` `a83d233c29b7916381f82242d2c9b29d0fccfa1945341a79f2d6c6b3a1eb9dc7`. Documentation-only worktree changes do not affect the test inputs. The result verifies this recorded local worktree state; the resulting commit and remote CI remain to be checked.

### <a id="ops-auto-048"></a>OPS-AUTO-048 — Concurrent consumption of an MFA recovery link

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-08, the isolated `EmailVerificationIntegrationTests#concurrentEmailRecoveryRequestsConsumeTokenExactlyOnce` run passed (1 test, 0 failures, 0 errors, 0 skipped; finished 07:30:56 +07:00). The subsequent focused recovery integration run, `bash scripts/maven.sh '-Dtest=EmailVerificationIntegrationTests,MfaRecoveryDisabledModeIntegrationTests' test`, passed 26 tests (0 failures, 0 errors, 0 skipped; `BUILD SUCCESS`; finished 07:32:00 +07:00).

The new test submits five concurrent `POST /api/v1/auth/mfa/recovery` requests with the same token through separate MockMvc worker threads against disposable PostgreSQL/Redis Testcontainers. Exactly one request returned `200` and four returned `400`. Persisted state confirms the token was consumed, the target requires MFA reenrollment and has no enrolled Email OTP factor, and the old target session is revoked. Exactly one `EMAIL_LINK_COMPLETED` audit record and one recovery-completion email were produced. Email delivery uses the test recording implementation; no external SMTP provider or production deployment was exercised.

Runtime: local Maven/JUnit on macOS with Eclipse Temurin Java `25.0.5+8`; Testcontainers used Docker Desktop `29.7.2`. Git `HEAD` was `03076cb905a9c12bc36570b31db7964f8e292257`; the worktree was dirty. The tested `EmailVerificationIntegrationTests.java` source SHA-256 was `ab25ecb582c1b04ad69ec7851c9e7012048aabc1572ecfa68bfaffdb55197995`.

### <a id="ops-auto-049"></a>OPS-AUTO-049 — Rate-limit endpoint recovery after window expiry

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `reproducible` |

On 2026-12-08, `bash scripts/maven.sh '-Dtest=RedisRateLimitStoreIntegrationTests,RedisUnavailableAfterStartupIntegrationTests' test` passed 10 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 16:09:07 +07:00.

The new `RedisRateLimitStoreIntegrationTests.loginEndpointReturnsToValidationAfterConfiguredWindowExpires` test sends the same invalid-login request through the HTTP filter chain using the same client address. The first request reaches validation (`400`), the next is rate-limited (`429` with `Retry-After`), and after the configured two-second Redis window expires, the request reaches validation again (`400`). This complements the existing store-level expiration test with an endpoint-level recovery assertion. The same run also passed `RedisUnavailableAfterStartupIntegrationTests`, which verifies HTTP `503` after its test store injects a Redis connection failure; it does not simulate stopping the Redis container.

Runtime: local Maven/JUnit with disposable PostgreSQL and Redis Testcontainers; Eclipse Temurin Java `25.0.5+8`. Git `HEAD` was `d5797acd06f77d1b3b45233d5808fec1fc5a7500`; the worktree was dirty. `RedisRateLimitStoreIntegrationTests.java` SHA-256 `a902a8376beddb4e8176411e36f85692de49e84e2add0704456c3a0463e78352`.

### <a id="ops-auto-050"></a>OPS-AUTO-050 — Passkey challenge expiry, rejected assertions, and attempt limit

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-08, `bash scripts/maven.sh -Dtest=MfaServiceTests test` passed all 10 `MfaServiceTests`: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 16:49:38 +07:00.

The new unit cases verify that an expired passkey login challenge is rejected before the user lookup or WebAuthn verifier and does not consume attempts; a verifier rejection (`WebAuthnException`) returns `401`, increments attempts, and records the MFA failure; and the final allowed failed attempt consumes the challenge, while replay neither calls the verifier nor repeats the failure side effect. The relying-party verifier is mocked, so these tests cover service handling and attempt accounting, not cryptographic signature verification or a browser ceremony. The current-JAR browser enrollment/sign-in evidence remains in [`OPS-MAN-038`](functional-operational-manual-evidence.md#ops-man-038); invalid cryptographic assertions, expiry, and the attempt limit have not been retested in a browser.

Runtime: local Maven/JUnit on macOS with Eclipse Temurin Java `25.0.5+8`; no database was used and repository/service collaborators were mocked. Git `HEAD` was `d5797acd06f77d1b3b45233d5808fec1fc5a7500`; the worktree was dirty. `MfaServiceTests.java` SHA-256 `4544f0abcc1f38da5ab90a500d4629b8fd12ca1d01b63e6945eeef7a5be02805`; `MfaService.java` SHA-256 `a3a7dca3656424979f7c9f939bc3cf94b139ec0b6b689a2e408a67af8271e223`. These target-file fingerprints do not identify the complete working tree.

### <a id="ops-auto-051"></a>OPS-AUTO-051 — Passkey enrollment, login, rejection, and concurrent consumption integration

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-08, `bash scripts/maven.sh clean -Dtest=PasskeyLoginIntegrationTests test` passed all 7 `PasskeyLoginIntegrationTests`: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 17:12:47 +07:00. The clean build recompiled the test source.

The Spring Boot/MockMvc integration tests use disposable PostgreSQL and Redis Testcontainers and the production WebAuthn relying-party verifier, with locally generated P-256 authenticator credentials. They exercise ordinary passkey enrollment and required enrollment during login through the registration endpoint, then verify persisted credentials and successful authentication. Additional cases reject a cryptographically invalid signature and an expired challenge without issuing tokens, consume the challenge at the configured failed-attempt limit without repeating effects on replay, and race two valid HTTP assertions against one challenge. The concurrent case returns exactly one `200` and one `401`, updates the credential signature counter once, and persists exactly one active refresh token.

This is integration coverage using a synthetic authenticator, not a physical authenticator or browser run. Manual browser checks for invalid signatures, expiry, and maximum attempts remain open; see [`OPS-MAN-038`](functional-operational-manual-evidence.md#ops-man-038) and [`OPS-MAN-039`](functional-operational-manual-evidence.md#ops-man-039) for the existing browser evidence.

Runtime: local Maven/JUnit on macOS with Eclipse Temurin Java `25.0.5+8`; Testcontainers `2.0.5` used disposable PostgreSQL and Redis services on Docker Desktop. Git `HEAD` was `d5797acd06f77d1b3b45233d5808fec1fc5a7500`; the worktree was dirty. `PasskeyLoginIntegrationTests.java` SHA-256 `d122138220e7fd165549e6253724c9b88564e83e9c9fdbaf9e4a5f9708740c4f`; `MfaService.java` SHA-256 `a3a7dca3656424979f7c9f939bc3cf94b139ec0b6b689a2e408a67af8271e223`. These target-file fingerprints do not identify the complete working tree.

### <a id="ops-auto-052"></a>OPS-AUTO-052 — Service-client write-scope feature toggle

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-08, `bash scripts/maven.sh -Dtest=ServiceAuthPropertiesTests,ServiceClientServiceTests test` passed 9 unit tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 20:22:12 +07:00. Coverage verifies the default is read-only, enabling the flag adds `service.write`, disabling it removes that scope even if present in the base allowlist, and the service rejects a write-scope update while disabled without saving the client.

`bash scripts/maven.sh -Dtest=ServiceClientCredentialsIntegrationTests test` passed 3 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 20:20:23 +07:00. The test context configures only `service.read` in `allowed-scopes` and sets `write-scope-enabled=true`; the existing HTTP/JWT lifecycle then provisions and updates to `service.write`, confirms the existing secret remains usable, and rejects the previously issued token with `401` on JAVARA. PostgreSQL/Redis use disposable Testcontainers and the real Spring filter chain. This is automated local coverage; packaged-JAR and manual verification remain separate.

Runtime: local Maven/JUnit on macOS with Eclipse Temurin Java `25.0.5+8`; disposable PostgreSQL/Redis Testcontainers for integration. Git `HEAD` was `d5797acd06f77d1b3b45233d5808fec1fc5a7500`; the worktree was dirty. `ServiceAuthProperties.java` SHA-256 `379dded9b01cd0e4c84c74f62deac0af054ae7ee4fc1ba7a568e35d7fb9e4458`; `ServiceAuthPropertiesTests.java` SHA-256 `93e0503f91405eac5b821c28d5e7c9afe56466f62eed86d6e06863bd2b453e28`; `ServiceClientServiceTests.java` SHA-256 `31f146304d8f933f6562853ab394fdb58df96e114c01b6e528c34d5a6ac54c1c`; `ServiceClientCredentialsIntegrationTests.java` SHA-256 `8dbe732c83a3e6e3c3af23b40ef626719d26af2243eaea8fc8f20da4006e0f3b`; packaged defaults `src/main/resources/application.yml` SHA-256 `fc1ba2759f8d8f83ca0e15d0a4b8bce04bf28bd51e8fd386d6904314e1441a88`; local `config/application.yml` SHA-256 `2e2a5c32284ddf8f1b0cf7493c605467ca4f87886e9967a63d1ceb8ba8ee2f7e`. Target-file fingerprints do not identify the complete worktree.

### <a id="ops-auto-053"></a>OPS-AUTO-053 — Standard response envelope for service-client revoke

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-08, `bash scripts/maven.sh -Dtest=ServiceClientCredentialsIntegrationTests test` passed 3 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 21:08:23 +07:00. The revoke request now returns HTTP `200` with the standard JAVARA response envelope (`httpCode: 200`, `success: true`, and `Service client revoked successfully`); the same lifecycle verifies that the client is listed as `REVOKED`, its previous service token is rejected with `401`, and further token grants are rejected. The integration uses disposable PostgreSQL/Redis Testcontainers and the real Spring filter chain.

`bash scripts/maven.sh -DskipTests package` completed with `BUILD SUCCESS` at 21:08:55 +07:00. The packaged `target/javara-0.0.1-SNAPSHOT.jar` SHA-256 is `7f4ae2ab3287aabb093ecaec366102cb66480e3647a2104399dac8867b62bbdb`. Runtime: local macOS with Temurin Java `25.0.5+8`; source `HEAD` `d5797acd06f77d1b3b45233d5808fec1fc5a7500`, dirty worktree. `ServiceClientController.java` SHA-256 `9e382caac0d8735396d88c1a478ef4c647732047eb9954d89ab65495b8700c67`; `ServiceClientCredentialsIntegrationTests.java` SHA-256 `03ff8357675524172ecdc2035e2cd1a606ed216e2e603b4997d8f819128cdbb4`. The targeted manual DELETE check against this artifact returned HTTP `200` with the standard envelope; see [`OPS-MAN-095`](functional-operational-manual-evidence.md#ops-man-095).

### <a id="ops-auto-054"></a>OPS-AUTO-054 — Enforce disabled service-write policy on token issuance and use

| Field | Value |
|---|---|
| Automated-test mapping | `mapped` |
| Execution status | `completed` |
| Result | `passed` |
| Evidence provenance | `incomplete` |

On 2026-12-08, `bash scripts/maven.sh -Dtest=ServiceClientStoredWriteScopeDisabledIntegrationTests,ServiceClientCredentialsIntegrationTests test` passed 4 integration tests: 0 failures, 0 errors, 0 skipped (`BUILD SUCCESS`), finished at 21:54:37 +07:00. With `write-scope-enabled=false`, the token endpoint grants `service.read` to a new client provisioned through `ServiceClientService` and to a legacy client whose stored scopes contain both read and write; it rejects `service.write` with OAuth `invalid_scope` for both. A valid unexpired legacy `service.write` token is rejected by JAVARA's resource-server path with `401` while disabled. The test verifies the selected recovery policy: when the same client remains active and unchanged, an unexpired prior token is accepted by the decoder again after `service.write` is re-enabled. This does not revoke or delete stored client scopes.

The token-endpoint validator composes Spring Authorization Server's default requested-vs-registered-client scope validator with JAVARA's effective allowlist check. The policy is per instance and takes effect on restart. Every token-issuer and resource-server instance sharing this issuer must receive the same configuration; a rolling rollout with mixed values temporarily has mixed policy. For permanent emergency invalidation, revoke the affected client and provision a replacement after restoring the desired policy. Automated local coverage only; post-change manual verification and deployment-wide rollout are not tested.

`bash scripts/maven.sh -Dtest=ServiceAuthPropertiesTests,ServiceClientServiceTests test` passed 9 unit tests: 0 failures, 0 errors, 0 skipped, finished at 21:52:16 +07:00. `bash scripts/maven.sh -DskipTests package` completed with `BUILD SUCCESS` at 21:54:56 +07:00; packaged JAR SHA-256 is `1afa0e604c8a710d65078ca116f3ac39bf81718dc2095f555e4d9c151e8dd6e6`.

Runtime: local Maven/JUnit on macOS with Temurin Java `25.0.5+8`; disposable PostgreSQL/Redis Testcontainers; source `HEAD` `06b4a897e3282483585198415cde3920fc74aacf`, dirty worktree. `ServiceAuthorizationServerConfiguration.java` SHA-256 `a774871ae1ef488478d423b1d76e72786cd7defc392d8f0a823ffaa2e61dcef3`; `ServiceClientStoredWriteScopeDisabledIntegrationTests.java` SHA-256 `30091fb8a4d7dd37478c3f1e092a7c939a5f7e77bda685b763e763f6132086e6`. Target-file fingerprints do not identify the complete worktree.

## Source revision notes

- [`OPS-AUTO-009`](functional-operational-automated-evidence.md#ops-auto-009) ran on the exact clean source revision `a0fc3bc84bd2e0cfabc6a3787ca7992b1743bf6e`.
- [`OPS-AUTO-011`](functional-operational-automated-evidence.md#ops-auto-011) and [`OPS-MAN-016`](functional-operational-manual-evidence.md#ops-man-016) use `883684107db7e539ccc61a8851961e24def666dc` as a Git base only; their working-tree fingerprints are also needed to identify the tested source.
- [`OPS-AUTO-008`](functional-operational-automated-evidence.md#ops-auto-008) and [`OPS-MAN-006`](functional-operational-manual-evidence.md#ops-man-006)–[`OPS-MAN-013`](functional-operational-manual-evidence.md#ops-man-013) cite `efffa492df10fe961a80462dfceb768c89e0deaa` as a base reference, not as a pin to their uncommitted working trees.
- The commit linked from [`OPS-AUTO-012`](functional-operational-automated-evidence.md#ops-auto-012), [`0bd4836`](https://github.com/elsyahtech/javara/commit/0bd483604cdfa9dfd0289ef6b04125e5ec183021), identifies committed test cases, not a proven test-run SHA. It is contextual for [`OPS-MAN-017`](functional-operational-manual-evidence.md#ops-man-017)–[`OPS-MAN-023`](functional-operational-manual-evidence.md#ops-man-023), not a confirmed source pin for those local runs.

## Evidence metadata index

Use Evidence ID to join these metadata tables to the detailed evidence records above. The `Result` field remains with each record.

### Source and binary identity

| Evidence ID | Commit SHA | Build/JAR fingerprint |
|---|---|---|
| `OPS-AUTO-001` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-002` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-003` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-004` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-005` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-006` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-007` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-008` | efffa492df10fe961a80462dfceb768c89e0deaa (base/reference only; see details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-009` | a0fc3bc84bd2e0cfabc6a3787ca7992b1743bf6e | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-010` | not recorded | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-011` | 883684107db7e539ccc61a8851961e24def666dc (base/reference only; see details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-012` | 0bd483604cdfa9dfd0289ef6b04125e5ec183021 (base/reference only; see details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-013` | 5c9ed2575d3cd8f1dbbd6e09ddaf655582b7c367 | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-014` | ee1c8a5c54b4688fdb4b7906b7d927af7633da9e (base/reference only; see details) | d4bc4a7234db7e153ba55fb5febfa651780fd9f15d053f7b47b5db421e9913fa (build output; test suite did not execute JAR) |
| `OPS-AUTO-015` | 0f1c22edfa974ee63f3d13cb55b66c90c85192b9 (base/reference only; see details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-016` | 0f1c22edfa974ee63f3d13cb55b66c90c85192b9 (base/reference only; see details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-017` | e776be6c17622122fc4825ddb8acc3d3674f7772 | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-018` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-019` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-020` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-021` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-022` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-023` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-024` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-025` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-026` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-027` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-028` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-029` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-030` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-031` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-032` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-033` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-034` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-035` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see CORS/source/test and JAR fingerprints in details) | efe66c1efd59332350781478143382a8a4bcdfea6b3d8987eb8b8886b107aec0 |
| `OPS-AUTO-036` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-037` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-038` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-039` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-040` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see source/test fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-041` | e776be6c17622122fc4825ddb8acc3d3674f7772 (base; see source/test fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-042` | a11faf7c03e6ce9251fcbc59aa495c0dc37acace (base; see source/test fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-043` | a11faf7c03e6ce9251fcbc59aa495c0dc37acace (base; see source/test fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-044` | a11faf7c03e6ce9251fcbc59aa495c0dc37acace (base/reference only; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-045` | 4accb57d6e72666d5efefcc9613a1b2038b650d6 (base/reference only; see source/test fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-046` | 4accb57d6e72666d5efefcc9613a1b2038b650d6 (base/reference only; see test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-047` | 4accb57d6e72666d5efefcc9613a1b2038b650d6 (dirty worktree; see modified test-source fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-048` | 03076cb905a9c12bc36570b31db7964f8e292257 (dirty worktree; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-049` | d5797acd06f77d1b3b45233d5808fec1fc5a7500 (dirty worktree; see test-source fingerprint in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-050` | d5797acd06f77d1b3b45233d5808fec1fc5a7500 (dirty worktree; see target-file fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-051` | d5797acd06f77d1b3b45233d5808fec1fc5a7500 (dirty worktree; see target-file fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-052` | d5797acd06f77d1b3b45233d5808fec1fc5a7500 (dirty worktree; see target-file fingerprints in details) | not applicable (automated tests; no packaged JAR exercised) |
| `OPS-AUTO-053` | d5797acd06f77d1b3b45233d5808fec1fc5a7500 (dirty worktree; see target-file fingerprints in details) | 7f4ae2ab3287aabb093ecaec366102cb66480e3647a2104399dac8867b62bbdb |
| `OPS-AUTO-054` | 06b4a897e3282483585198415cde3920fc74aacf (dirty worktree; see target-file fingerprints in details) | 1afa0e604c8a710d65078ca116f3ac39bf81718dc2095f555e4d9c151e8dd6e6 |


### Test context

| Evidence ID | Environment | Database state | Test date | Tester |
|---|---|---|---|---|
| `OPS-AUTO-001` | not recorded | not recorded | 2026-11-29 | Automated runner; operator not recorded |
| `OPS-AUTO-002` | not recorded | not recorded | 2026-12-01 | Automated runner; operator not recorded |
| `OPS-AUTO-003` | not recorded | not recorded | 2026-11-30 | Automated runner; operator not recorded |
| `OPS-AUTO-004` | Local (see detailed result) | Redis failure was injected through a test store; no physical outage | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-005` | Mocked test environment (see detailed result) | not recorded | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-006` | not recorded | PostgreSQL test-service connection limit reached; 9 errors, 0 assertion failures | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-007` | not recorded | not recorded | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-008` | Testcontainers (see detailed result) | PostgreSQL 16.15, Redis 7 | 2026-12-02 | Automated runner; operator not recorded |
| `OPS-AUTO-009` | Testcontainers (see detailed result) | not recorded | 2026-12-03 | Automated runner; operator not recorded |
| `OPS-AUTO-010` | not recorded | PostgreSQL/Redis test services; email delivery used a recording test implementation | 2026-12-03 | Automated runner; operator not recorded |
| `OPS-AUTO-011` | Local (see detailed result) | not recorded | 2026-12-03 | Automated runner; operator not recorded |
| `OPS-AUTO-012` | not recorded | PostgreSQL unique-preference constraint exercised | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-013` | Testcontainers (see detailed result) | No session or refresh-token row persisted after denied login | 2026-12-04 | Automated runner; operator not recorded |
| `OPS-AUTO-014` | not recorded | not recorded | 2026-12-04 | Automated runner; operator not recorded |
| `OPS-AUTO-015` | not recorded | not recorded | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-016` | not recorded | not recorded | not recorded | Automated runner; operator not recorded |
| `OPS-AUTO-017` | Local JUnit process; repository/service collaborators mocked | not applicable; no database used | 2026-12-06 16:35:57 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-018` | Local JUnit process; repository/service collaborators mocked | not applicable; no database used | 2026-12-06 17:10:20 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-019` | Local JUnit/Spring context runner; bootstrap service mocked | not applicable; no database used | 2026-12-06 17:29:16 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-020` | Spring Boot integration test; disposable PostgreSQL/Redis Testcontainers | PostgreSQL 16.15, Redis 7; existing ADMIN state unchanged across second application-context startup | 2026-12-06 17:57–18:00 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-021` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | PostgreSQL 16.15, Redis 7; bootstrap ADMIN, successful login/session; email delivery captured by mock | 2026-12-06 18:28–18:30 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-022` | Spring Boot integration test; two successive contexts read the same temporary external YAML file; disposable PostgreSQL/Redis Testcontainers | PostgreSQL 16.15, Redis 7; existing ADMIN unchanged, disabled configuration loaded by both contexts, password absent | 2026-12-06 19:04–19:06 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-023` | Local JUnit process; `ApiAuthenticationEntryPoint` invoked with mock servlet requests for representative protected paths | not applicable; no database used | 2026-12-07 01:09:36 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-024` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | PostgreSQL session and refresh-token rows unchanged by an unauthenticated protected-route request | 2026-12-06 20:47 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-025` | Local JUnit/Spring method-security context; actual `RoleAuditController` proxy with mocked service | not applicable; no database used | 2026-12-06 21:26:52 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-026` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | Authenticated USER denied role-audit access; ADMIN permitted and audit response verified | 2026-12-06 21:30:20 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-027` | Local JUnit process; real UserService/AuthService/EmailNotificationService with repository and event publisher mocked | not applicable; no database used; no durable account state | 2026-12-06 21:40 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-028` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | Created user authenticated; cleanup confirmed absent user, session, and refresh-token rows; email delivery recorded by mock | 2026-12-06 21:50 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-029` | Local JUnit process; real UserService with repository and dependent services mocked | not applicable; no database used | 2026-12-06 22:44 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-030` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | Inactive login created no session/active refresh token; after reactivation, successful HTTP login created one of each | 2026-12-07 00:43 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-031` | Local JUnit process; real UserService/EmailVerificationService with repository, email, and session-revocation collaborators mocked | not applicable; no database used | 2026-12-07 00:50 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-032` | Spring Boot/MockMvc integration test; disposable PostgreSQL/Redis Testcontainers | HTTP registration, verification, email change, old-session denial, old-address login denial, and new-address login passed; email delivery recorded by test double | 2026-12-07 | Automated runner; operator not recorded |
| `OPS-AUTO-033` | Local JUnit process; real UserService and PasswordResetService with repositories, revocation, policy, email, and suspicious-authentication collaborators mocked | not applicable; no database used | 2026-12-07 01:14:48 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-034` | Spring Boot/MockMvc integration tests; disposable PostgreSQL/Redis Testcontainers | Password-change reauthentication and reset lifecycles passed; sessions revoked and old/new credentials behaved as expected | 2026-12-07 01:20:14 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-035` | Local CORS unit tests and Spring Boot/MockMvc password-reset form integration | Same-origin opaque-origin reset form passed; cross-site opaque-origin behavior remains denied | 2026-12-07 | Automated runner; operator not recorded |
| `OPS-AUTO-036` | Local JUnit process; real session-management/token/rotation/logout services with repositories and revocation collaborators mocked | not applicable; no database used | 2026-12-07 02:05:57 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-037` | Spring Boot/MockMvc integration tests; disposable PostgreSQL/Redis Testcontainers | terminate-all and refresh replay revoked all tested sessions/tokens; wrong-password termination preserved sessions | 2026-12-07 02:10:29 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-038` | Local JUnit/Spring method-security and service unit tests; role/audit collaborators mocked | not applicable; no database used | 2026-12-07 02:15:20 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-039` | Spring Boot/MockMvc integration tests; disposable PostgreSQL/Redis Testcontainers | Role assignment/audit/deletion and inactive/suspended/deleted eligibility passed | 2026-12-07 02:19:57 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-040` | Local JUnit/Spring method-security unit tests and Spring Boot/MockMvc integration tests | Unit collaborators mocked; integration uses disposable PostgreSQL/Redis Testcontainers and verifies client list status and secret exclusion | 2026-12-07 03:32:19 / 03:33:36 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-041` | Local JUnit/Spring method-security and revision tests; Spring Boot/MockMvc integration tests | Unit collaborators mocked; integration uses disposable PostgreSQL/Redis Testcontainers to verify immediate stale-token rejection on JAVARA | 2026-12-07 04:00:37 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-042` | Local JUnit process; real `MfaService` with repository and OTP-delivery collaborators mocked | not applicable; no database used | 2026-12-07 22:16:22 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-043` | Local JUnit and Spring Boot/MockMvc integration tests; real `MfaService` | Unit tests use mocked collaborators; integration uses disposable PostgreSQL/Redis Testcontainers and recording email delivery | 2026-12-07 23:02:27 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-044` | Local Maven/JUnit and Spring Boot/MockMvc; disposable PostgreSQL/Redis and Mailpit SMTP Testcontainers | SMTP enrollment and OTP verification passed; the setup-script checks and all 476 Maven tests also passed | 2026-12-07 23:13–23:49 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-045` | Local Maven/JUnit; real `MfaRecoveryService` with repository and downstream-service collaborators mocked; fixed clock | not applicable; no database used | 2026-12-08 04:12:14 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-046` | Local Maven/JUnit; Spring Boot/MockMvc integration tests | Disposable PostgreSQL and Redis test services; recording email delivery | 2026-12-08 approximately 04:20 +07:00 | Automated runner; operator not recorded |
| `OPS-AUTO-047` | Local macOS 15.8.3 x86_64; Temurin Java 25.0.5; Maven Wrapper 3.10.1; `make test` | Project-wide suite; database/service state managed by individual test contexts | 2026-12-08, finished 06:10:20 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-048` | Local Maven/JUnit; Spring Boot/MockMvc with five concurrent recovery requests | Disposable PostgreSQL/Redis Testcontainers; recording email delivery; one success and four rejections with one audit/email effect | 2026-12-08 07:30:56 (isolated test), 07:32:00 (focused suite) +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-049` | Local Maven/JUnit; Spring Boot/MockMvc integration tests | Disposable PostgreSQL/Redis Testcontainers; endpoint returns to validation after expiry; Redis failure path uses injected connection exception | 2026-12-08 16:09:07 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-050` | Local Maven/JUnit; `MfaService` with repository and relying-party collaborators mocked | not applicable; no database used | 2026-12-08 16:49:38 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-051` | Local Maven/JUnit; Spring Boot/MockMvc; production WebAuthn relying-party verifier | Disposable PostgreSQL/Redis Testcontainers; synthetic P-256 authenticator; enrollment, login, invalid signature, expiry, attempt limit/replay, and concurrent assertion cases | 2026-12-08 17:12:47 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-052` | Local Maven/JUnit; Spring Boot/MockMvc service-client tests | Unit checks for default-off/opt-in scope behavior; integration uses disposable PostgreSQL/Redis Testcontainers and verifies HTTP provisioning/update with `service.write` enabled | 2026-12-08 20:20:23 / 20:22:12 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-053` | Local Maven/JUnit; Spring Boot/MockMvc service-client integration test; Temurin Java 25.0.5 | Disposable PostgreSQL/Redis Testcontainers; service-client revoke returns the JAVARA envelope and invalidates the client's token/grant | 2026-12-08 21:08:23 +07:00; package 21:08:55 +07:00 | Automated runner; operator (user) |
| `OPS-AUTO-054` | Local Maven/JUnit; Spring Boot/MockMvc; Temurin Java 25.0.5 | Disposable PostgreSQL/Redis Testcontainers; new/legacy stored scopes, disabled grant rejection, disabled resource-server token rejection, and re-enabled-token recovery policy | 2026-12-08 21:54:37 +07:00; package 21:54:56 +07:00 | Automated runner; operator (user) |
