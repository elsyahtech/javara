# Phase 4 — Documentation Contradiction Analysis

## Baseline and method

- Audit baseline: `c4a558969b03caac80410a3bfc0dcb354a52a3ad`.
- Source and documents were checked at that baseline. The baseline contains
  **70 tracked Markdown files**; the complete document inventory is
  [DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md).
- Source cross-checks were selective and focused on high-impact claims. The
  review did not enumerate every DTO, status code, authorization expression,
  failure path, generated schema, deployment profile, or historical test run.
  The existing bounded API-review caveat in
  [DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md) remains in
  force.

The categories below distinguish document-to-document conflicts, source
comparisons, test-evidence comparisons, and formal assessment records. No
security disposition was changed as part of this analysis.

## Findings

### CON-001 — ASVS summary totals disagree with the matrix result rows

- **Documents:** [security/assessment/README.md](security/assessment/README.md),
  [security/assessment/scope.md](security/assessment/scope.md),
  [security/asvs-matrix.md](security/asvs-matrix.md), and
  [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md).
- **Type:** Documentation vs documentation; summary vs requirement-level
  assessment record.
- **Evidence:** The four summaries state `4 Fail`, `17 Pending`, and
  `324 Not assessed` (345 total). Counting the 345 requirement rows in the
  ASVS matrix's **Result** column at the baseline yields `4 Fail`,
  `18 Pending`, and `323 Not assessed`. The matrix itself identifies the
  “Result” column in its header. `scope.md` says the matrix is the
  authoritative per-requirement checklist.
- **Canonical owner currently recorded:** `security/asvs-matrix.md` owns
  requirement-level dispositions; `security/assessment/README.md` is an
  index/status summary; `scope.md` owns assessment boundary; the V6/V7 review
  owns its chapter history.
- **Impact/severity:** **P2** — one requirement's status is effectively
  ambiguous in the rollup, which can mislead auditors about assessment
  progress. This discrepancy alone does not establish a security weakness.
- **Recommendation:** Ask the assessment owner to identify which matrix row
  should be `Pending` versus `Not assessed`, then reconcile the rollups in all
  four pages from the assessor-approved matrix. Do not choose the row or alter
  a formal disposition based only on this count.
- **Confidence:** 10/10 that the rollup and row counts disagree. This does not
  establish which requirement status is correct; that decision belongs to the
  assessment owner.

Reproduction of the result-column count from the repository root:

```bash
git show c4a558969b03caac80410a3bfc0dcb354a52a3ad:docs/security/asvs-matrix.md \
  | awk -F'|' '/^\| `v5\.0\.0-/ {gsub(/^[ \t]+|[ \t]+$/, "", $5); n[$5]++}
    END {for (s in n) print s, n[s]}'
```

### CON-002 — V6/V7 review-date label is ambiguous after a later test entry

- **Document:** [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md).
- **Type:** Documentation vs test-evidence chronology; the date label's
  intended scope is unclear.
- **Evidence:** “Status and scope” says `Current review date: 2026-11-28`;
  “Verification performed” later records a `2026-11-30` `make test` result.
  The same later entry says the invocation SHA and raw output were not
  retained, so the result remains unpinned. The earlier date may identify a
  checkpoint rather than a false or superseded date.
- **Canonical owner currently recorded:** The V6/V7 review owns review
  chronology and chapter-level conclusions; the evidence ledger owns run-level
  provenance.
- **Impact/severity:** **P2** — readers cannot tell whether the review date
  includes the later evidence or marks an earlier checkpoint.
- **Recommendation:** See [STA-001](DOCUMENTATION-STALE-CONTENT-ANALYSIS.md):
  retain `2026-11-28` as a checkpoint unless the review owner confirms a later
  full review; label the subsequent test entry separately and retain its
  unpinned limitation.
- **Confidence:** 10/10 that the two dates are present; 6/10 that they
  contradict, since the earlier date may be a checkpoint.

## Cross-checks without a verified contradiction

| Category | Documents/evidence compared | Result and boundary |
|---|---|---|
| Documentation vs source — tenancy/module configuration | Tenancy guide, external IdP and module-selection instructions; `application.yml`, `TenancyConfiguration`, and `FeatureModulesConfiguration`. | The checked claims agree: packaged default is `SINGLE`; shared mode requires a resource server plus an auth API or identity management; external IdP mode rejects built-in auth token issuance and service authentication. This is not a full property/default audit. |
| Documentation vs source — migration sequence | Migration guide/tutorial and `src/main/resources/db/migration/`. | Source ends at V16 and the docs present V17 as an example after checking the current maximum. No discrepancy found. |
| Documentation vs test evidence — feature behavior | Selected tutorial/API statements and the existing Phase 3 test/evidence mappings. | No direct pass/fail contradiction was confirmed in the sampled set. Test-class existence and historical pass summaries were not treated as proof of current behavior. |
| Documentation vs security assessment — tenancy | User tenancy guide, tenant security model, assessment scope, and ASVS matrix. | The materials separate current `SHARED` implementation from the older pinned assessment baseline and explicitly state that implementation is not proof of end-to-end isolation. No contradiction found in that distinction. |

“No verified contradiction” applies only to the listed checks and does not
imply an exhaustive contract or security review.
