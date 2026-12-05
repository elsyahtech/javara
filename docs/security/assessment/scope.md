# JAVARA Security Assessment Scope

## Status

The assessment is in progress. The pinned source baseline review of V6 and V7
recorded 21 requirements as failing. Remediation in commit `b009b8a` and the
current worktree changes that disposition to 4 `Fail`, 17 `Pending`, and 324
`Not assessed`; none is verified as `Pass`. These remediation changes are not
part of the pinned baseline. See the [authentication and session management
review](authentication-session-review.md).

## Assessment baseline

| Field | Value |
|---|---|
| Standard and target | OWASP ASVS v5.0.0, Level 3 |
| Required outcome | Satisfy all 345 requirements; no exclusions without explicit Auditor approval |
| Source repository | `elsyahtech/javara` |
| Branch at baseline | `postgres` |
| Assessed source commit | `aacdb7858552fe2cfd35eb40ae04808d0e33c120` |
| Worktree at baseline | Clean |
| Requirement checklist | [ASVS matrix](../asvs-matrix.md) |

This assessment is pinned to the source commit above. Any later source changes
require an impact review and may require rerunning relevant verification.

## Product objective

JAVARA is intended to be a reusable, modular, configurable, secure foundation
for multiple companies and customer solutions, including banking,
finance/fintech, manufacturing, automotive, energy, and startups. This is an
intended product objective, not a verified capability.

The assessment covers the JAVARA baseline, not every customer application or
deployment built from it. ASVS Level 3 is the application-security baseline;
it does not by itself establish production readiness or compliance with
industry-specific, contractual, or jurisdictional requirements.

## Repository scope

The following areas are in scope for source-based evidence discovery and
verification:

- The Spring Boot API, user authentication, authorization, token lifecycle,
  cookie/CSRF behavior, and service-client authentication.
- API security configuration, CORS, rate limiting, error handling, and
  security-related properties.
- PostgreSQL and Redis integration where it affects security controls.
- Existing unit and integration tests, security configuration examples, and
  operational documentation in the assessed source commit.

The matrix remains the authoritative per-requirement checklist. Evidence
references should identify the exact source file and symbol, test name and
command, or external evidence artifact, and must refer to the assessed commit
or a later explicitly identified revision. Record each run in the
[evidence ledger](evidence-ledger.md), including its environment and full
build SHA; keep automated results distinct from manual observations.

## Outside repository-only verification

The source repository cannot prove the controls in a customer's live
environment. The following require separate scope and evidence from the
customer or operations owner:

- Production hosting, network boundaries, TLS termination, firewall rules,
  secrets/KMS, and database/Redis/cloud configuration.
- CI/CD access controls and execution records, production monitoring, alerting,
  incident response, backup/restore drills, and disaster recovery.
- Customer-specific data classifications, tenant configuration, risk
  acceptance, regulatory obligations, and independent penetration-test
  results.

Do not include credentials, private keys, live tokens, personal data, or
unredacted production configuration in this repository or assessment evidence.

## Open decisions

| Decision | Current status | Required outcome |
|---|---|---|
| Multi-company isolation model | At the pinned baseline, `SHARED` was rejected at startup. Later worktree code supports `SINGLE` and `SHARED` tenancy, tenant context, membership, and onboarding. Selected automated global-link/tenant authorization paths are recorded in [`AUTO-E006`](evidence-ledger.md), and a partial local onboarding smoke is recorded in [`OPS-MAN-002`](../../assessments/functional-operational-manual-evidence.md#ops-man-002). These do not establish exhaustive isolation assurance or deployment behavior. | Review tenant-owned access paths and operational boundaries against an explicitly identified source revision. Reuse the existing test evidence and add tests only for uncovered paths; do not repeat tests solely because their results were not linked from an index. |
| Supported customer deployment profiles | Open | Define supported environments and responsibility boundaries between JAVARA and each customer. |
| Industry and jurisdiction overlays | Open | Identify applicable requirements per customer use case; do not infer them from ASVS. |
| Independent assessment scope | Open | Agree assessor, target release, environment, methods, and report expectations. |

`SHARED` tenancy is implemented in later worktree code. Existing automated
tests and local smoke evidence support only their stated paths; they do not
establish a blanket claim of complete cross-tenant isolation or
sector-readiness. Review the evidence against the intended assessment revision
before making either claim.

## Assessment method

1. Triage each ASVS requirement for the agreed JAVARA baseline and record
   applicability with rationale. The default is in scope; do not exclude a
   requirement without explicit Auditor approval.
2. Discover and verify repository evidence against the exact requirement; the
   existence of code or a test alone is not a pass.
3. Keep production and customer controls pending until their operators provide
   sufficient evidence.
4. Record failures as findings with impact, owner, remediation, and retest
   evidence.
5. Have the Auditor or another qualified independent assessor review the
   scope, evidence, exceptions, and final claims.

Customer-facing claims must be limited to capabilities verified for a named
JAVARA release and its documented deployment profile.
