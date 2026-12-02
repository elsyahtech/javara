# Phase 4 — Stale Content Analysis

## Baseline and scope

- Audit baseline: `c4a558969b03caac80410a3bfc0dcb354a52a3ad`.
- The baseline contains **70 tracked Markdown documents**. See
  [DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md) for all paths and
  recorded states.
- The source cross-check is pinned to the same commit. The repository HEAD at
  audit start was `69395d1115aced8d3287d2ce453fea729e48017b`; its changes after
  the requested baseline touched documentation-checker material only, not
  application source.

The comparison covered already-recorded source/configuration checks and
targeted high-impact content: authentication/module modes, tenancy,
migrations, assessment baselines and evidence dates. This is not a full
configuration-variable inventory, generated API-schema check, or exhaustive
route/DTO review; see
[DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md) for the existing
API-audit boundary.

## Findings

### STA-001 — V6/V7 review date is ambiguous relative to a later test result

- **Document:** [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md),
  “Status and scope” and “Verification performed”.
- **Type:** Review-date metadata ambiguity / documentation-to-evidence
  chronology.
- **Evidence:** The status block says `Current review date: 2026-11-28`.
  Later in the same page, the record says `On 2026-11-30, make test passed
  347 tests`. It also states that the invocation SHA and raw output were not
  retained, so that later run is unpinned evidence. The 2026-11-28 date may be
  a review checkpoint; the document does not say whether it is intended to
  cover the later entry.
- **Canonical owner currently recorded:** The V6/V7 review owns chapter-level
  review history; [security/assessment/evidence-ledger.md](security/assessment/evidence-ledger.md)
  owns run-level evidence and provenance.
- **Impact/severity:** **P2** — assessors may misread the page's freshness or
  whether the later test is included in the review checkpoint.
- **Recommendation:** Preserve `2026-11-28` as a checkpoint unless the review
  owner confirms a later full review. In an approved update, label it
  explicitly as a checkpoint and identify the 2026-11-30 run as a subsequent
  evidence entry. Do not convert the unpinned test result into a
  requirement-level pass.
- **Confidence:** 10/10 that both dates are recorded; 6/10 that the date is
  stale, because it may intentionally identify a checkpoint.

### STA-002 — Historical security evidence is older than current tenancy behavior

- **Documents:** [security/assessment/repository-inventory.md](security/assessment/repository-inventory.md)
  and [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md).
- **Type:** Historical snapshot; intentionally outdated for current-source
  guidance.
- **Evidence:** The repository inventory is explicitly pinned to source commit
  `aacdb7858552fe2cfd35eb40ae04808d0e33c120` and records that its initial
  search found no tenant model. The same page has a separate “Current worktree
  update” describing later tenant/membership migrations. The current source
  at the Phase 4 baseline includes migrations V8–V16 and `SHARED` tenancy.
  The Phase 3 inventory marks both security documents `Outdated`, and the
  feature catalog is named as the current source map.
- **Canonical owner currently recorded:** [FEATURE-CATALOG.md](FEATURE-CATALOG.md)
  for current implementation mapping; current behavior is owned by
  [guide/tenancy-and-roles.md](guide/tenancy-and-roles.md); historical ASVS
  claims remain with the assessment record and require assessor approval.
- **Impact/severity:** **P3 while clearly labeled; P1 if quoted as current
  tenant-isolation evidence.** The baseline documents already state the source
  boundary and limitations.
- **Recommendation:** Preserve these historical records. Do not refresh or
  rewrite the pinned findings as if they described the current source; link to
  the current catalog and current tenancy guide when present-day behavior is
  needed.
- **Confidence:** 10/10. The pinned SHA, historical observation, later
  worktree note, and current inventory status are explicit.

## Checks with no stale-content finding in the reviewed scope

| Area | Baseline evidence | Disposition |
|---|---|---|
| Migration version | Source migration directory ends at `V16__mark_external_identity_recovery_invitations.sql`. The migration guide and tutorial use `V17` as an example and instruct readers to check the current maximum first. | Not stale. `V17` is the next-version example, not a claim that V17 already exists. |
| Packaged tenancy/auth defaults | `src/main/resources/application.yml` sets `app.tenancy.mode: SINGLE` and `app.features.auth-api: true`; the tenancy guide describes `SINGLE` as default. | No mismatch found in these values. |
| External IdP/module compatibility | `FeatureModulesConfiguration` rejects external IdP mode while built-in `auth-api` or service authentication remains enabled. The external IdP guides/tutorials set built-in auth off and identity management/resource server on. | No contradiction found in the checked profile. Other configurations were not exhaustively audited. |
| Assessment history | The repository inventory and V6/V7 review identify their pinned historical source baseline and the later-worktree boundary. | Historical content is not itself a stale-current instruction; the date issue is recorded in STA-001. |

These are bounded checks, not a declaration that all settings, endpoints,
examples, or security evidence are current.
