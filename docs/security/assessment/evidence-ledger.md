# ASVS Evidence Ledger

## Purpose and status

This ledger records evidence references for the JAVARA ASVS v5.0.0 Level 3
assessment. It supplements, and does not replace, the pinned baseline,
historical findings, or requirement dispositions in
[assessment scope](scope.md) and the
[authentication and session review](authentication-session-review.md).

Evidence here is not an ASVS pass declaration. The assessment remains in
progress; historical findings remain visible after remediation, and no
requirement is marked `Pass` by this ledger. Local test results do not prove
staging or production controls. No production-readiness claim is made.

Do not add passwords, tokens, OTPs, email addresses, private keys, raw IP
addresses, or customer data. Record only the outcome, status code where
relevant, environment class, and a stable evidence reference.

## Source and build references

| Reference | Full commit or build identifier | Meaning |
|---|---|---|
| `BASE-001` | `aacdb7858552fe2cfd35eb40ae04808d0e33c120` | Pinned, clean source baseline under assessment; see [scope](scope.md). |
| `REM-001` | `b009b8a0b229efa18ebfcb2c94cd47723d52dd94` | Recorded remediation commit. Historical baseline findings remain in the review. |
| `HEAD-001` | `f79aba1e9acbd7a9ba6314c623fd9a9bf1df79dd` | Repository HEAD when this ledger was prepared. The worktree is dirty; this is not a clean assessment candidate. |
| `WT-001` | No immutable SHA; `HEAD-001` plus uncommitted changes | Local working-tree build. Use only for results that explicitly identify this working tree; do not cite it as a reproducible release. |

`BASE-001` is the assessment baseline, not the current implementation.
`REM-001` and later code are remediation evidence only. A test result must not
be attached to a commit unless the test's source tree was recorded or can be
verified from an immutable CI artifact.

## Automated evidence

Automated results are separated from manual observations. Aggregate suite
success shows regression coverage, not that every ASVS requirement passed.

| Evidence ID | Requirement mapping | Run and result | Environment | Build / commit binding | Limitation |
|---|---|---|---|---|---|
| `AUTO-E001` | Cross-cutting regression; not requirement-specific | `make test` — 347 tests, 0 failures, 0 errors; completed 2026-11-30 | Local development checkout | The exact invocation SHA and raw test artifact were not captured. The tested state was later committed as `HEAD-001`, but the run cannot be tied conclusively to that commit; it remains unpinned. | Does not establish any individual ASVS requirement as `Pass`. |
| `AUTO-E002` | Supplementary External IdP regression; no V6/V7 requirement mapping established | `ExternalIdpAuthenticationConfigurationTests` and `ExternalIdpAuthenticationIntegrationTests` — 10 tests, 0 failures, 0 errors, 0 skipped; 2026-12-01 15:05 +07 | Local development checkout, Java 25.0.5 | `WT-001`; test output identifies the local project but no immutable tree SHA. | Maven emitted private-feed metadata `401` warnings; the test build still succeeded. Validates the selected External IdP behavior only, not a V6/V7 requirement-level assessment. |
| `AUTO-E003` | AUTH-06 / V6.3.5, partial | One local unit-test result from `SuspiciousAuthenticationServiceTests` (8 tests in the class); aggregate result, run date, and invocation SHA not recorded | Local unit-test run | Unpinned working tree; see the V6/V7 review | The recorded synthetic source sequence checks change-detection decision logic only. It does not test the current risk-step-up flow, HTTP address extraction, proxy trust, or delivered email. |
| `AUTO-E004` | AUTH-02–04 / V6.2.3, V6.2.4, V6.2.12, partial | Focused password-policy command recorded in the V6/V7 review — 48 tests, 0 failures, 0 errors | Local unit/integration tests | Run SHA/date not recorded; remediation source is associated with `REM-001` and later work | Sample password datasets are not production-approved; no dataset provenance, license, coverage, or freshness evidence. |
| `AUTO-E005` | AUTH/SES regression, cross-cutting | Focused authentication/session command recorded in the V6/V7 review — 32 tests, 0 failures, 0 errors, 0 skipped | Local tests | Run SHA/date not recorded | The selected tests cover only their implemented scenarios; this aggregate is not a requirement-by-requirement verification. |
| `AUTO-E006` | Supplementary External IdP regression; no ASVS requirement mapping established | `./mvnw -Dtest=ExternalIdpJwtAuthenticationConverterTests,ExternalIdpJwtDecoderConfigurationTests,ExternalIdpAuthenticationIntegrationTests,ExternalIdentityGlobalLinkAuthorizationIntegrationTests test` — 32 tests, 0 failures, 0 errors, 0 skipped; 2026-12-02 00:54 +07 | Local development checkout, Java 25.0.5 | `WT-001`; exact source SHA and retained raw artifact are not recorded | Maven emitted private-feed metadata `401` warnings; tests still passed. JWT/JWKS and SMTP behavior use controlled test fixtures/mocks, not a live IdP or SMTP provider. This is regression evidence, not an ASVS pass or staging/production validation. |

Earlier aggregate results (including 198, 225, and 242 test runs) remain
historically documented in the
[V6/V7 review](authentication-session-review.md). Their exact run SHA or
complete environment metadata was not captured, so they are not treated as
immutable build evidence here. Keep old results as history; do not replace
them with a newer count.

## Manual local evidence

Below are local smoke-test observations summarized from the dated entries in
the [V6/V7 review](authentication-session-review.md). These observations are
not independently verified and do not replace requirement-specific
verification.

| Evidence ID | Requirement mapping | Observed behavior | Environment | Build / date | Status and limits |
|---|---|---|---|---|---|
| `MAN-E001` | AUTH-07 / V6.3.7; AUTH-08 / V6.3.8 | Registration verification, resend, duplicate registration generic response, and consumed verification-link behavior were exercised. | Local JAVARA with local SMTP delivery | 2026-11-26 and 2026-11-28; exact source SHA not captured | Smoke evidence only. No addresses, links, or tokens are retained. Timing analysis and full requirement review remain open. |
| `MAN-E002` | AUTH-02 / V6.2.3; AUTH-09 / V6.4.3; AUTH-10 / V6.4.6; SES-06 / V7.4.3 | Password change and user-controlled recovery were exercised; old credentials and affected sessions were rejected. Administrator emergency reset/recovery was also exercised. | Local JAVARA; single-tenant checks where recorded | 2026-11-26 to 2026-11-28; exact source SHA not captured | Smoke evidence only; SMTP failure recovery and full requirement-specific review remain open. |
| `MAN-E003` | SES-04 / V7.4.1; SES-05 / V7.4.2; SES-06 / V7.4.3; SES-07 / V7.4.5; SES-08 / V7.5.1; SES-09 / V7.5.2 | Logout, session listing/termination, account deactivation/deletion, password-change revocation, and verified email change were exercised. | Local JAVARA; single-tenant checks where recorded | 2026-11-26 to 2026-11-28; exact source SHA not captured | Smoke evidence only. Some individual response statuses were not retained; the detailed review preserves those qualifications. |
| `MAN-E004` | SES-01 / V7.1.1; SES-02 / V7.1.2 | Idle timeout behavior and the concurrent-session cap/slot reuse were exercised. A separate disabled-idle-timeout check confirmed refresh after the access token expired. | Local JAVARA, `SINGLE` tenancy where recorded | Local records span 2026-11-26–2026-11-28; timeout checks on 2026-11-28; exact source SHA not captured | Does not manually verify the maximum absolute session-duration boundary. Access-token expiry and session expiry must not be conflated. |
| `MAN-E005` | AUTH-11 / V6.3.6, partial; AUTH-07 / V6.3.7, partial | Email OTP enrollment/login, single-use challenge behavior, and related session revocation/notification were exercised. | Local JAVARA with email delivery; `SINGLE` where recorded | 2026-11-27 to 2026-11-28; exact source SHA not captured | Email OTP evidence is not evidence of phishing-resistant hardware MFA. No physical authenticator attestation was tested. |
| `MAN-HIST-E006` | AUTH-06 / V6.3.5, historical only | Earlier local test observed hard-lock behavior after failed password/MFA attempts. | Local JAVARA | 2026-11-27; exact source SHA not captured | Superseded by the risk-step-up behavior. Do not use this as evidence for the current flow; repeat the current AUTH-06 checklist in the review. |
| `MAN-E007` | AUTH-07 / V6.3.7 and AUTH-08 / V6.3.8, partial | Registration with an existing address returned the same generic `202` response as a new address and sent a notice stating no new account was created and no account details or credentials were changed. A new address received a verification message; verification returned `200`, and subsequent login succeeded. | Local JAVARA, PostgreSQL, local SMTP | 2026-12-01; exact source SHA not captured | Manual smoke evidence, not timing analysis or complete requirement verification. Tokens, addresses, and raw messages are intentionally omitted. |
| `MAN-E008` | Supplementary runtime-module behavior; no V6/V7 mapping established | With `auth-api=false`, login/register/email-change routes returned `404`. `/api/v1/users` returned `404` while `identity-management` was disabled; after enabling it, unauthenticated user-list/profile/create requests returned `401`. The root welcome endpoint returned `200`. | Local JAVARA, PostgreSQL; resource server enabled; requests had no valid Bearer token | 2026-12-01; exact source SHA not captured | Confirms route availability and unauthenticated responses for the tested configuration only. It does not verify successful JWT authentication, authorized operations, or create-user behavior after authentication. |
| `MAN-E009` | Supplementary role/authorization smoke test; no V6/V7 mapping established | The reported `ADMIN`/`USER` checks exercised user listing, access to own/other-user profiles, authorization denial (`403`), and access after logout (`401`). | Local JAVARA; exact configuration not fully captured | 2026-12-01; exact source SHA not captured | Scenario summary was captured from the test discussion; exact request/response artifacts and configuration were not retained. Treat as smoke evidence, not complete endpoint authorization coverage. |
| `MAN-E010` | AUTH-05 / V6.3.3, supplementary local WebAuthn-flow evidence only | `OPS-MAN-016` records ordinary browser passkey enrollment and login and is source-pinned to Git base `883684107db7e539ccc61a8851961e24def666dc` plus source/test/build snapshot SHA-256 `dc0e40ab4eeb2fafbfefd7a2e22c20b966972802dd096fa0a87cd248950e9136`. `OPS-MAN-017` records a fresh account receiving a `WEBAUTHN` `ENROLL` challenge (`202`), completing required enrollment (`POST /api/v1/auth/mfa/login/passkey/enroll`, `200`), then completing a later `WEBAUTHN` `VERIFY` login (`200`). The authenticated `GET /api/v1/auth/mfa` returned `200` with only `WEBAUTHN` enrolled and preferred; `EMAIL_OTP` and `WEBAUTHN` were allowed by policy. | Local JAVARA `SINGLE` profile and localhost browser client; required-enrollment run used a fresh verified account with no enrolled MFA | 2026-12-03 to 2026-12-04; `OPS-MAN-016` is source-pinned by the recorded tree fingerprint; `OPS-MAN-017` remains unpinned because no run-specific source SHA/runtime fingerprint was retained; [`0bd4836`](https://github.com/elsyahtech/javara/commit/0bd483604cdfa9dfd0289ef6b04125e5ec183021) is contextual, not a confirmed runtime revision | Supplementary smoke evidence only; not a full ASVS verification. The evidence remains incomplete because runtime artifacts and raw responses were not retained. `OPS-MAN-017` remains unpinned because no contemporaneous source/runtime binding was retained. Does not establish hardware-backed authenticator properties or attestation, production configuration, all authentication paths, or recovery. AUTH-05 remains `Fail`; see the [V6/V7 review](authentication-session-review.md) and detailed [`OPS-MAN-016`](../../assessments/functional-operational-manual-evidence.md#ops-man-016)/[`OPS-MAN-017`](../../assessments/functional-operational-manual-evidence.md#ops-man-017) records. |

No staging or production manual test is recorded. Keep the detailed observations,
including caveats and historical behavior, in the V6/V7 review rather than
overwriting them with this summary. The newest manual ASVS evidence entry is
`MAN-E010`, added on 2026-12-04, which links the local WebAuthn-flow results in
`OPS-MAN-016` and `OPS-MAN-017` as supplementary evidence for AUTH-05; it does
not change the `Fail` disposition or close the hardware-authenticator and
production evidence gaps. Earlier entries include the partial registration
checks in `MAN-E007` on 2026-12-01. None is a full manual assessment or a
staging/production test.

### External IdP coverage snapshot

The recorded manual checks `MAN-E001`–`MAN-E005` cover local registration,
password/recovery, session, and email-OTP flows. They do **not** document
external JWT/JWKS validation, External IdP tenant/identity behavior, or
invitation acceptance. Therefore those manual checks do not close the
External IdP test gaps raised by the auditor.

`AUTO-E006` adds focused automated regression coverage in four classes:

| Test class | Scenarios exercised |
|---|---|
| `ExternalIdpJwtAuthenticationConverterTests` | Trusted issuer and subject checks, service-principal rejection, local role and explicit claim mapping, authority resolution after tenant changes, and database failure while loading local authorities. |
| `ExternalIdpJwtDecoderConfigurationTests` | Signature, issuer, audience, expiry and not-before validation; missing subject/expiry; unsupported algorithm; multiple issuers; discovery; JWKS key rotation/unknown `kid`; and cached-key behavior during JWKS outage. |
| `ExternalIdpAuthenticationIntegrationTests` | Tenant membership and tenant-local identity isolation; duplicate-email/role/identity provisioning failures and rollback; invitation creation/provisioning, existing local target, verified email, replay/concurrency, expiry/revocation/suspended tenant, and recovery without restoring the old password; SMTP failure after commit. |
| `ExternalIdentityGlobalLinkAuthorizationIntegrationTests` | Global identity link/revoke authorization and listing scope, including revoked links and membership checks across shared tenants. |

These are focused tests of the listed behavior, not exhaustive tests of every
service branch or a complete security assessment. In particular, SMTP failure
is expected after commit: the invitation remains persisted and the listener
logs the delivery failure; the test does not claim retry/outbox behavior. The
run is on an unpinned local working tree and does not replace live-provider,
staging/production, or ASVS requirement-level verification.

Tenant-specific `CLAIMS` switching is intentionally not listed as a missing
test: the application rejects `CLAIMS` authorization in `SHARED` tenancy.
The converter test instead verifies that `JAVARA_ROLES` authorities are
resolved again when the active tenant changes.

## Requirement-to-evidence map

Disposition is copied from the historical V6/V7 review and is not changed by
the evidence IDs. `AUTO-E001` is an aggregate suite result; named test classes
and code references are retained in the review and its remediation references.
The remediation commit for the documented V6/V7 changes is `REM-001`; the
current `HEAD-001` is a later, dirty candidate rather than a clean assessment
build. Requirement-specific code and test references are in the corresponding
historical finding row and remediation-reference list in the V6/V7 review.

| Requirement | Current disposition | Automated evidence / code pointer | Manual evidence | Outstanding evidence |
|---|---|---|---|---|
| AUTH-01 — V6.1.2, V6.2.11 | Fail | Existing password-policy tests do not exercise the missing context-word rule; no passing test demonstrates this requirement. The gap and source pointers remain in the review. | — | Implement and verify context-specific password checks; assess complete requirement. |
| AUTH-02 — V6.2.3 | Pending | `AUTO-E001`, `AUTO-E004`; `AuthControllerTests`, `AuthServiceTests`, and `UserServiceTests` are referenced in the review. | `MAN-E002` | Retest the full re-authentication and password-change requirement on a pinned build. |
| AUTH-03 — V6.2.4 | Pending | `AUTO-E001`, `AUTO-E004`; `PasswordPolicyConfigurationTests` and `BootstrapAdminServiceTests` are referenced in the review. | — | Provide approved dataset with provenance, licensing, coverage, freshness, and integrity evidence. |
| AUTH-04 — V6.2.12 | Pending | `AUTO-E001`, `AUTO-E004`; `PasswordPolicyServiceTests` and configuration tests are referenced in the review. | — | Validate a production-quality breached-password corpus and deployment evidence. |
| AUTH-05 — V6.3.3 | Fail | `AUTO-E001` is a broad regression pass, not requirement-specific evidence. Profile coverage and the hardware-attestation gap are documented in the review. | `MAN-E010` (supplementary local WebAuthn-flow evidence only) | Verify approved phishing-resistant authenticators, all login paths, and recovery; no hardware attestation evidence exists. |
| AUTH-06 — V6.3.5 | Pending | `AUTO-E001`, `AUTO-E003`; `OPS-AUTO-013` verifies wrong bootstrap-password denial and absence of session issuance in integration tests. `OPS-MAN-024` records a local `401`, but its account-scoped session check is unconfirmed. Neither result establishes suspicious-attempt detection or notification. | `MAN-HIST-E006` is superseded, not current-flow evidence. | Complete current risk-step-up, notification, address/proxy, and requirement-specific retest. |
| AUTH-07 — V6.3.7 | Pending | `AUTO-E001`; `EmailVerificationIntegrationTests` and `EmailNotificationServiceTests` are referenced in the review. | `MAN-E001`, `MAN-E005`, `MAN-E007` (partial) | Verify all required notification paths, delivery failures, and durable operational handling. |
| AUTH-08 — V6.3.8 | Pending | `AUTO-E001`; response-equivalence integration coverage is described in the review. | `MAN-E001`, `MAN-E007` (partial) | Complete timing review and requirement-specific assessment. |
| AUTH-09 — V6.4.3 | Pending | `AUTO-E001`; password-recovery integration coverage is referenced in the review. | `MAN-E002` | Complete requirement-specific recovery review and failure-path verification. |
| AUTH-10 — V6.4.6 | Pending | `AUTO-E001`; emergency reset/recovery integration coverage is referenced in the review. | `MAN-E002` | Verify SMTP-failure recovery and complete requirement-specific assessment. |
| AUTH-11 — V6.3.6 | Pending | `AUTO-E001`; MFA profile and recovery-hook tests are referenced in the review. | `MAN-E005` | Verify the phishing-resistant profile, accepted authenticators, recovery, and every authentication path in the target environment. |
| SES-01 — V7.1.1 | Pending | `AUTO-E001`; automated lifetime behavior is described in the review. | `MAN-E004` | Manually verify the absolute maximum boundary and complete timeout/re-authentication risk review. |
| SES-02 — V7.1.2 | Pending | `AUTO-E001`; session-cap implementation/test notes are in the review. | `MAN-E004` | Retest edge cases and record risk rationale on a pinned build. |
| SES-03 — V7.3.2 | Pending | `AUTO-E001`; `AuthServiceTests.repeatedRefreshesPreserveAbsoluteExpiryAndRejectAtBoundary` is named in the review. | — | Retain a test artifact tied to a pinned build and complete requirement review. |
| SES-04 — V7.4.1 | Pending | `AUTO-E001`; `SessionTokenValidatorTests` and session lifecycle references are in the review. | `MAN-E003` | Verify remaining revocation causes and the full requirement on a pinned build. |
| SES-05 — V7.4.2 | Pending | `AUTO-E001`; account-status and session validation references are in the review. | `MAN-E003` | Repeat disable/delete scenarios with exact response records and complete requirement review. |
| SES-06 — V7.4.3 | Pending | `AUTO-E001`; password-change and session validation tests are referenced in the review. | `MAN-E002`, `MAN-E003` | Complete requirement-specific review and attach pinned test evidence. |
| SES-07 — V7.4.5 | Pending | `AUTO-E001`; administrator session termination is documented in the review. | `MAN-E003` | Verify audit trail and full admin-termination requirement. |
| SES-08 — V7.5.1 | Pending | `AUTO-E001`; email-change service/test references are in the review. | `MAN-E003` | Complete the requirement-specific email-change/re-authentication review. |
| SES-09 — V7.5.2 | Pending | `AUTO-E001`; session listing and termination coverage is documented in the review. | `MAN-E003` | Complete requirement review and retain a pinned test artifact. |
| SES-10 — V7.5.3 | Fail | No implementation or passing test evidence for sensitive-operation step-up. | — | Implement and verify sensitive-operation step-up, or obtain an approved exception with rationale and mitigations. |

## Updating the ledger

For each new automated or manual run:

1. Assign a unique evidence ID; never reuse an ID for a different run.
2. Record the exact ASVS requirement IDs only when the test directly exercises
   the mapped control. Mark cross-cutting suites as non-requirement-specific.
3. Record the command/test names, result counts or observed status codes,
   environment class, date/time, and full source/build SHA. If unavailable, say
   `not recorded`; do not infer it from the current `HEAD`.
4. Separate automated results from manual observations. Note whether
   evidence is local, staging, or production; do not imply one environment
   proves another.
5. Link code, tests, remediation commits, and any sanitized external artifact.
   Preserve the original finding and disposition after remediation.
6. Exclude secrets, account identifiers, tokens, passwords, OTPs, email
   addresses, raw IP addresses, and customer data.
