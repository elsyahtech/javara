# Phase 4 — Documentation Analysis Report

## Executive summary

This report records non-destructive duplication, stale-content, and
contradiction analysis against the requested baseline:

```text
c4a558969b03caac80410a3bfc0dcb354a52a3ad
```

That commit contains **70 tracked Markdown documents under `docs/`**. The
baseline inventory records 66 `Active`, 2 `Outdated`, and 2 `Incomplete`
documents; the five Phase 3 working papers are included in the 66 active
records. The complete file list and classifications are in
[DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md).

The current checkout at audit start was
`69395d1115aced8d3287d2ce453fea729e48017b`. Its changes after the requested
baseline were limited to documentation-checker material; the application
source tree was unchanged. All source comparisons in this phase are pinned to
the requested baseline, not inferred from later commits.

The original Phase 4 pass added four working papers without moving, merging,
deleting, or rewriting baseline documents. This auditor follow-up updates
those analysis papers and the checker documentation; it does not change
application source, the ASVS matrix, or any formal assessment disposition.

## Findings by priority

| Priority | Finding | Type | Documents | Confidence | Disposition |
|---|---|---|---|---:|---|
| P2 | [CON-001](DOCUMENTATION-CONTRADICTION-ANALYSIS.md): ASVS summary says 4/17/324, while the matrix result rows count 4/18/323. | Documentation vs assessment record | ASVS matrix, assessment README, scope, V6/V7 review | 10/10 for discrepancy | Assessment-owner reconciliation required; no disposition changed. |
| P2 | [CON-002](DOCUMENTATION-CONTRADICTION-ANALYSIS.md) / [STA-001](DOCUMENTATION-STALE-CONTENT-ANALYSIS.md): `2026-11-28` may be a checkpoint, while a later `2026-11-30` test entry exists. | Date-scope ambiguity | V6/V7 review | 10/10 for dates; 6/10 for staleness | Label the earlier date as a checkpoint if confirmed; preserve unpinned evidence limitation. |
| P3 | [DPA-001](DOCUMENTATION-DUPLICATION-ANALYSIS.md): two tutorials repeat the external-user module profile; `rate-limiting: false` is optional when `auth-api` is off. | Partial duplication, no behavior mismatch found | Identity-management and runtime-module tutorials | 10/10 for optional setting | Keep both; no need to align this flag solely for the profile. |
| P2 | [DPA-003](DOCUMENTATION-DUPLICATION-ANALYSIS.md): assessment status rollups are repeated; the current mismatch is recorded in CON-001. | Intentional summary duplication | Four security-assessment pages | 10/10 | Keep concise summaries derived from the matrix; reconcile together. |
| P3 | [DPA-002](DOCUMENTATION-DUPLICATION-ANALYSIS.md): tenancy behavior and security model share concepts but have distinct audiences and owners. | Conceptual overlap / intentional reference | Tenancy guide and tenant security model | 9/10 | Preserve ownership boundary; no consolidation proposed. |
| P3 | [DPA-004](DOCUMENTATION-DUPLICATION-ANALYSIS.md): feature IDs recur across the catalog and Phase 3 crosswalks. | Intentional reference | Catalog, inventory, gap analysis, ownership map | 9/10 | Preserve their distinct responsibilities and keep the catalog authoritative for IDs. |
| P3, guarded | [STA-002](DOCUMENTATION-STALE-CONTENT-ANALYSIS.md): older security evidence describes a pinned source baseline that predates current tenancy. | Historical snapshot | Repository inventory and V6/V7 review | 10/10 | Preserve as historical; do not present as current-source proof. |

No P0 or P1 contradiction was verified in the reviewed scope. The historical
tenancy records would have greater impact if quoted outside their explicit
baseline caveat; that risk is already mitigated by their labels and current
source pointers.

## Baseline inventory and document roles

- **Active:** 66, including the five Phase 3 working papers.
- **Outdated/historical:** 2 — `security/assessment/authentication-session-review.md`
  and `security/assessment/repository-inventory.md`.
- **Incomplete:** 2 — `security/asvs-matrix.md` and
  `tutorial/database-backups.md`.
- **Whole-page exact duplication:** none found in the normalized screening.
- **Intentional references:** guide/tutorial pairs, the feature catalog and
  documentation crosswalks, security-assessment summaries, and the
  `features/README.md` compatibility pointer. These were not treated as
  duplicates solely because they share feature IDs or terminology.

See [DOCUMENTATION-DUPLICATION-ANALYSIS.md](DOCUMENTATION-DUPLICATION-ANALYSIS.md)
for comparison method and pair-level ownership, and
[DOCUMENTATION-STALE-CONTENT-ANALYSIS.md](DOCUMENTATION-STALE-CONTENT-ANALYSIS.md)
for snapshot and source-version checks.

## Source, test, and assessment boundaries

- Packaged `SINGLE` tenancy default and external IdP/module compatibility were
  checked against the baseline configuration classes.
- Migration instructions were compared with the V1–V16 migration set; V17
  is explicitly a next-version example, not a claim that V17 exists.
- The review did not re-run application tests or tutorials. Historical test
  records were not upgraded to current evidence, and an unpinned run remains
  unpinned.
- The duplication screen is reproducible using the command in
  [DOCUMENTATION-DUPLICATION-ANALYSIS.md](DOCUMENTATION-DUPLICATION-ANALYSIS.md).
- Link checker v1.2.0 and its 10-test regression suite were run locally for
  this follow-up. The auditor reported no GitHub Actions run or combined-status
  evidence; no CI pass is claimed, and CI integration remains deferred.
- Endpoint comparison remains selected, not exhaustive: this phase did not
  enumerate every DTO, status code, authorization expression, generated API
  schema, or every failure path. The limit in
  [DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md) remains valid.
- Security status totals require the assessment owner's decision. This report
  does not alter ASVS results or claim security verification.
- Decisions made after auditor review and the remaining Phase 5 gate are
  recorded in the
  [Remediation Decision Register](DOCUMENTATION-REMEDIATION-DECISIONS.md).

Detailed contradiction evidence and bounded source checks are in
[DOCUMENTATION-CONTRADICTION-ANALYSIS.md](DOCUMENTATION-CONTRADICTION-ANALYSIS.md).

## Recommended next actions

1. Keep CON-001 open until the assessment owner selects the correct
   requirement-level status and approves reconciliation of the matrix and
   summaries; do not select a row by inference.
2. Treat `2026-11-28` as the V6/V7 review checkpoint and `2026-11-30` as a
   separate, unpinned test result. The checkpoint label is now explicit.
3. Keep the two DPA-001 tutorials as distinct workflows; do not add a shared
   profile reference unless their owners later identify a need.
4. Preserve historical source baselines and findings, using additive,
   clearly labeled links to current implementation documentation.
5. Proceed with the Phase 5 documentation quality gate under the recorded
   carry-forward approval; keep CON-001 open until the assessment owner
   resolves it. Structural consolidation remains outside this analysis and
   approval-gated.

## Completion boundary

The 70-file baseline was enumerated and screened using the reproducible
command in the duplication analysis; document states were reconciled with the
Phase 3 inventory; candidate overlap, known historical snapshots, the
status-count discrepancy, and the review-date ambiguity are recorded with
owners, evidence, impact, confidence, and recommendations.
The source/API comparison remains explicitly bounded. The register records
follow-up dispositions; it does not approve consolidation or change formal
security assessment results.
