# Phase 4 — Remediation Decision Register

## Purpose and status

This register records decisions following the Phase 4 auditor review. It
selects dispositions without treating the audit as authorization to change
formal security findings. Decisions were recorded on 2026-12-02. ASVS
reconciliation remains open, so Phase 5 is not yet cleared to start.

## Decisions

| ID | Finding / topic | Decision | Status and implementation |
|---|---|---|---|
| DEC-001 | CON-001 — ASVS summary and matrix counts disagree. | Keep open until the assessment owner identifies the affected requirement and approves its status (`Pending` or `Not assessed`). Do not choose a row or change formal dispositions by inference. | **Open.** Existing matrix and summaries remain unchanged. The assessment owner must reconcile the requirement row and then approve coordinated updates to the matrix and rollups. |
| DEC-002 | CON-002 — review date and later test chronology. | Treat `2026-11-28` as a review checkpoint. Present the `2026-11-30` 347-test run as subsequent, unpinned evidence; it does not establish a requirement-level pass. | **Implemented.** The V6/V7 review labels the earlier date as a checkpoint and retains the later run's provenance limitation. |
| DEC-003 | DPA-001 — repeated external-user module setup. | Keep the two tutorials as distinct workflows; do not create a shared profile reference now. The module-compatibility and provider-configuration guides retain their respective canonical ownership. | **Recorded.** No tutorial content was consolidated or rewritten. Revisit only if owners identify material configuration drift. |
| DEC-004 | Historical security documents. | Preserve pinned findings, source baselines, and provenance. Add clearly labeled pointers to current implementation documentation without presenting current behavior as part of the historical assessment. | **Implemented.** Additive current-documentation pointers were added to the repository inventory and V6/V7 review; historical findings and baseline claims were not rewritten. |

## Phase 5 gate

CON-001 remains unresolved. Do not treat Phase 5 as approved to begin until
the assessment owner resolves the matrix row and approves the corresponding
summary reconciliation, or the auditor and assessment owner explicitly accept
carrying the open discrepancy into Phase 5 with a documented reason.

## Evidence and boundaries

- [CON-001 and CON-002 evidence](DOCUMENTATION-CONTRADICTION-ANALYSIS.md)
- [DPA-001 evidence](DOCUMENTATION-DUPLICATION-ANALYSIS.md#dpa-001-external-user-module-setup-is-repeated-in-two-tutorials)
- [STA-001 evidence](DOCUMENTATION-STALE-CONTENT-ANALYSIS.md#sta-001-v6v7-review-date-is-ambiguous-relative-to-a-later-test-result)
- [Phase 4 analysis report](DOCUMENTATION-ANALYSIS-REPORT.md)

This register records documentation decisions only. It does not change ASVS
status, assert production readiness, or claim that a test run is pinned when
its invocation SHA and raw output were not retained.
