# JAVARA Documentation Restructure Plan

## Status and guardrails

This is a **proposal**, not authorization to reorganize existing URLs.
Phase 3 completed an inventory and ownership review only. Preserve every
current documentation path, do not move/rename/delete pages, and do not
perform broad consolidation. Any future page may be converted into a
compatibility pointer only after its content is reviewed, the canonical owner
is approved, and old inbound links have been checked.

The deliverables supporting this plan are
[DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md),
[DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md),
[DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md), and
[DOCUMENTATION-GAP-ANALYSIS.md](DOCUMENTATION-GAP-ANALYSIS.md).
The stable Phase 2 feature index remains
[FEATURE-CATALOG.md](FEATURE-CATALOG.md).

## Proposed staged structure (no path changes)

| Reader need | Existing canonical route to retain | Navigation/ownership rule |
|---|---|---|
| Learn, configure, integrate, troubleshoot | `docs/guide/` | One guide owner for each behavior/config/API topic. `guide/README.md` and `guide/configuration.md` route; they do not duplicate details. |
| Perform a workflow | `docs/tutorial/` | Tutorial owns prerequisites, steps, expected observations and cleanup; guide owns normative contract. Keep all existing tutorial URLs. |
| See available feature IDs and trace code/tests | `docs/FEATURE-CATALOG.md` | One source-derived index, one stable row per feature ID, separate implementation/configuration/test/evidence mappings. `docs/features/README.md` stays as a compatibility pointer. |
| Assess functional/operational work | `docs/assessments/` | Keep concise evidence and workflow results separate from tutorial instructions and formal ASVS dispositions. |
| Assess security requirements | `docs/security/assessment/` and `docs/security/asvs-matrix.md` | Security assessor owns scope, requirement dispositions, historical findings and evidence. Do not reconcile security status solely through a documentation cleanup. |
| Understand logical data design | `docs/database-logical-model.md` | Database reference remains separate from physical Flyway and seed workflow documentation. |
| Understand documentation governance | `docs/DOCUMENTATION-STRUCTURE.md` and `docs/EVIDENCE-STANDARD.md` | These own organization, semantics and the quality gate. |

## Controlled stages

| Stage | Work | Approval and dependency | Exit condition |
|---|---|---|---|
| 1. Stabilize inventory (current) | Record document state, owner, reader, Phase 2 IDs, observed mismatches, and uncertainty. Preserve paths. | No content reorganization approval required; source owner review still recommended. | Every Markdown document and all 31 IDs are accounted for; unresolved state is explicit. |
| 2. Establish manual quality gate (current) | Require link/anchor validation, guide/tutorial/catalog/evidence review, and code/test cross-check for relevant claims. Record non-execution. Use `python3 tools/validate_doc_links.py` for the local link/anchor check. | Engineering maintainers must adopt the checklist in review practice. The local helper is not wired into current build/workflows. | Reviewers have a repeatable checklist and do not claim unrun validation. |
| 3. Fill approved high-priority content gaps | Propose an operations guide for backup/restore; an External IdP invitation/recovery tutorial; and clearer request-ID/security-header/error pointers. | Backup guide requires an operations owner and approved restore/DR safety boundaries. IdP tutorial requires an identity owner and controlled provider/account. Other guides require feature owner approval. | Content has named owner, reviewed assumptions, linked tests/evidence and explicit environment limits. |
| 4. Refresh historical assurance references | Decide whether to refresh the old repository inventory and authentication/session review against a pinned current source revision. | **Explicit assessor approval required.** Keep original source baseline, findings, dates, and run evidence; do not overwrite historical disposition. | New review is dated/pinned and explicitly distinguishes baseline, remediations, retests and current disposition. |
| 5. Consider deduplication (deferred) | Only after owner sign-off, replace genuinely redundant passages with links to the approved canonical page. | **Explicit maintainer + content-owner approval required.** Check inbound links, compatibility URLs, release/docs links and historical evidence first. | No path is removed; old path remains a valid pointer where feasible; link test passes. |
| 6. Consider CI enforcement (deferred) | Evaluate wiring the existing local Markdown relative-link/anchor helper into CI and possibly adding catalog-ID consistency checks. | **Separate CI approval required.** Confirm parser/anchor behavior against the project renderer; local helper does not validate source truth or API contracts. | A tested check runs in CI, reports actionable failures, and is not mistaken for source-truth validation. |

## Approval and dependency register

| Proposed change | Required approval | Dependencies / non-claim |
|---|---|---|
| Create a canonical backup/restore operations guide | Operations owner and repository maintainer | Identify supported storage providers, retention/cleanup, restore verification and recovery responsibility. Current PostgreSQL and S3-compatible local checks do not prove AWS or production DR. |
| Add IDP-002 invitation/recovery tutorial | External identity feature owner and maintainer | Safe disposable IdP/user, SMTP policy, recovery preconditions and SHARED/platform-admin boundaries; live-provider execution must be recorded separately. |
| Add dedicated browser WebAuthn evidence | MFA owner and test-environment owner | Compatible browser/authenticator and controlled origin; tutorial existence is not an execution result. |
| Update dated security assessment documents | Security assessor | Pin source/build and preserve historical baseline evidence; only assessor may change formal ASVS disposition. |
| Change canonical ownership or retire/convert a page | Existing content owner and maintainer | Link inventory, compatibility path plan, reader impact and review of duplicate content. No such change authorized here. |
| Wire local documentation checker into CI | Maintainer/CI owner | Review existing helper semantics and renderer compatibility; manual source/config/API cross-check remains necessary regardless. |

## Quality gate for future documentation and feature changes

Use the [Evidence Standard](EVIDENCE-STANDARD.md) as the required review
checklist. At minimum:

1. Identify affected feature ID(s) and canonical owner from
   [DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md).
2. Compare defaults, property names, endpoints/methods, authz boundaries,
   tenancy/provider behavior, errors, migrations and deployment examples with
   production code and relevant tests.
3. Update the canonical guide, tutorial when its executable steps change,
   Feature Catalog mappings, and operational/security assessment only when
   evidence/disposition changes.
4. Validate relative links and anchors for changed Markdown and preserve
   compatibility paths.
5. State which tutorials/checks were actually run, their build/environment
   boundaries, and which remain unverified. A source/test link alone is not a
   passing result.
6. Record remaining approvals and blockers instead of silently marking them
   complete.

Today this gate is manual. `make test` validates application code/tests, not
Markdown navigation or documentation claims. A local link-check helper exists
at `tools/validate_doc_links.py`, but no CI job invokes it.
