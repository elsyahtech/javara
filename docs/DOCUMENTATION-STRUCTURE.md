# Documentation Structure and Governance

## Purpose

This document defines where JAVARA documentation belongs and which page owns
each kind of information. The goal is one navigable portal with distinct paths
for users, engineers, and auditors, without moving existing pages before
content ownership and duplication have been reviewed.

The [documentation portal](README.md) is the entry point. The
[Feature Catalog](FEATURE-CATALOG.md) is the code-derived map of capabilities,
documentation, tests, and evidence.

## Reader paths

| Reader | Need | Start here |
|---|---|---|
| JAVARA user/developer | Install, configure, call APIs, and troubleshoot | [Getting started](guide/getting-started.md), [Tutorials](tutorial/README.md), [Guides](guide/README.md) |
| Engineer/integrator | Understand implementation areas, configuration contracts, tests, and integration points | [Feature Catalog](FEATURE-CATALOG.md), [Development and testing](guide/development-and-testing.md), feature-specific guides |
| Auditor/assurance | Trace test evidence, security requirements, known limitations, and residual risk | [Functional/operational scenario matrix](assessments/functional-operational-testing.md), [automated evidence](assessments/functional-operational-automated-evidence.md), [manual evidence](assessments/functional-operational-manual-evidence.md), [Evidence standard](EVIDENCE-STANDARD.md), [Security assessment](security/assessment/README.md) |

## Canonical ownership

| Content type | Canonical location | Owns |
|---|---|---|
| Portal and reader routing | `docs/README.md` | Entry paths and links, not detailed feature instructions. |
| Feature identity and cross-links | `docs/FEATURE-CATALOG.md` | Stable feature IDs, code entry points, documentation links, test locations, evidence references, implementation/verification state, and known gaps. |
| Usage, behavior, and configuration | `docs/guide/` | Explanations, configuration contracts, API behavior, and troubleshooting. A guide is the canonical user-facing explanation of its topic. |
| Troubleshooting navigation and playbooks | `docs/guide/troubleshooting.md`, `docs/troubleshoot/` | The guide page is the symptom index; each file in `docs/troubleshoot/` owns one detailed diagnosis and recovery procedure. Add new cases to the detail directory and the index without duplicating procedures. |
| Executable workflows | `docs/tutorial/` | Prerequisites, exact steps, expected observations, and safe cleanup. A tutorial is not evidence that someone completed it. |
| Functional and operational verification | `docs/assessments/` | Concise verification knowledge and evidence references for feature workflows. Keep this separate from ASVS dispositions. |
| Security requirements and assessment | `docs/security/` | Threat/security references, ASVS requirement mapping, formal findings, and security evidence. |
| Database model reference | `docs/database-logical-model.md` | Logical data model; feature pages should link here rather than reproduce it. |
| Documentation rules | `docs/DOCUMENTATION-STRUCTURE.md`, `docs/EVIDENCE-STANDARD.md` | Page ownership, evidence semantics, and change requirements. |

## Tutorial authoring and usability

Every tutorial starts with **What you will do**, a **Beginner**,
**Intermediate**, or **Advanced** label, an approximate time estimate, and
**Before you start**. Continue with numbered actions and show the expected
result where the reader needs to decide whether to proceed. Include
troubleshooting, cleanup, and a next step when they help the reader complete
the task or leave the environment safely; do not add empty sections.
Define unfamiliar terms briefly before relying on them.

Time estimates assume listed prerequisites are ready and are not usability
results. Do not claim a tutorial works for first-time JAVARA users based only
on its author's review. To assess that claim, observe a developer who has not
used JAVARA following the tutorial without engineer help. Record whether they
understand its goal, prepare the environment, finish without guessing,
recognize expected results, use troubleshooting for common errors, and explain
what they accomplished. A failed criterion remains open until the instructions
are improved and the affected task is retested.

## Feature identity and traceability

Every code-derived feature area receives a stable domain ID, for example
`AUTH-001`, `TEN-001`, `IDP-001`, or `DB-001`. IDs are identifiers, not
severity or completion scores. Once published, do not reuse an ID for a
different capability.

The [Feature Catalog](FEATURE-CATALOG.md) contains the Phase 2 source-tree
inventory and its current mapping states. The inventory is reconciled against
the reviewed source areas, but individual feature mappings can still be
`Not assessed` where scenario-level or documentation-level review remains
open.

For each feature, the catalog should link:

1. Main production-code entry points and relevant configuration.
2. Canonical guide and tutorial, or explicitly mark the mapping state.
3. Unit, integration, and negative/concurrency tests as separate mappings
   where they apply.
4. Functional/operational evidence and its limitations.
5. ASVS requirements only when the mapping is established in the security
   assessment. The catalog does not declare ASVS requirements passed.

For each mapping, use `Mapped`, `Partial`, `Missing`, `Not assessed`, or
`Not applicable — <reason>` as defined in the Feature Catalog. Do not treat
`Not assessed` as evidence that an artifact is absent, or use `Not applicable`
without a feature-specific rationale.

Features may be grouped when they share an implementation boundary, but
related capabilities that need separate verification (for example JWT
validation and session lifecycle) should have distinct IDs or clearly
separable entries.

## State vocabulary

Do not use one status to mean both implementation and validation. Track them
independently:

- **Implementation:** `Implemented`, `Partially implemented`,
  `Not implemented`, or `Not assessed`.
- **Test coverage:** `mapped`, `partial`, or `not_mapped`. This says whether
  relevant test sources are linked and how much of the stated feature scope
  they cover; it does not report a run outcome.
- **Execution result:** `passed`, `failed`, `not_run`, or `not_recorded`.
  `not_run` requires an explicit record that the named check was not executed;
  use `not_recorded` when the run outcome cannot be established from retained
  records.
- **Evidence quality:** `reproducible`, `incomplete`, `unpinned`, or
  `no_evidence`. This describes provenance and reproducibility, not coverage or
  whether a run passed.
- **Documentation mapping:** `Mapped`, `Partial`, `Missing`, `Not assessed`,
  or `Not applicable — <reason>`. `Missing` means the relevant review found no
  required document; `Not assessed` means the mapping has not been checked.
- **ASVS:** use the disposition in the security assessment only; never infer
  `Pass` from implementation or a passing test.

Coverage, execution result, and evidence quality are independent dimensions.
For example, linked test sources can have a recorded passing run while the
evidence remains unpinned. `No evidence` is an evidence-quality value; it must
not be used to imply that test coverage is not mapped or that a test was not
run.

Use `Not assessed` when source inspection has not established absence. Lack of
a test record is not proof that no test or implementation exists.

## Existing structure and staged change

The current directories remain in place:

- `guide/` and `tutorial/` continue serving different purposes.
- `assessments/` records functional and operational verification.
- `security/assessment/` remains the formal ASVS assessment workspace.
- `features/README.md`, if linked from an older page, remains a compatibility
  pointer to the canonical `FEATURE-CATALOG.md`.

The redesign is staged:

1. Establish portal, page ownership, stable feature identity, and evidence
   rules.
2. Inventory code features and map existing guides, tutorials, tests, and
   evidence. Identify missing or uncertain links without claiming completeness.
3. Review duplication, obsolete pages, conflicts, and missing owners.
4. Consolidate only confirmed duplicates. Preserve old links with redirects or
   compatibility pages where possible, and never delete historical assessment.
5. Apply the documentation quality gate to future feature changes.

Do not perform broad file moves or content consolidation during inventory.

## Documentation change rule

For every feature change, review each of these documentation areas and record
the outcome in the change review:

1. **Guide** — check behavior, configuration, API semantics, and
   troubleshooting affected by the change.
2. **Tutorial** — check executable steps, prerequisites, and expected results
   for affected user workflows.
3. **Reference** — check the relevant API, configuration, or data-model
   reference. Reference pages include [API Usage](guide/api-usage.md),
   [Configuration](guide/configuration.md), and the
   [database logical model](database-logical-model.md), as applicable.
4. **Feature Catalog** — review the feature row for changed source entry
   points, tests, documentation links, evidence, and known gaps.
5. **Evidence ledger** — check
   [security assessment evidence](security/assessment/evidence-ledger.md)
   when security evidence changes, and relevant functional/operational
   evidence records when those change. Add evidence only for checks actually
   run and retain its scope and provenance.

For each area, record one of `Updated`, `Reviewed — no change`, or
`Not applicable — <reason>`. If a needed document or verification does not
exist, record the gap rather than marking it not applicable. A review does
not require editing every document in all five areas.

Record the review in the pull request or change notes, using this table or an
equivalent checklist:

| Area | Outcome | Document, rationale, or gap |
|---|---|---|
| Guide |  |  |
| Tutorial |  |  |
| Reference |  |  |
| Feature Catalog |  |  |
| Evidence ledger |  |  |

Update only the canonical page for each fact and link to it from other pages.
Do not infer an ASVS disposition from implementation, test existence, or a
local run; formal assessment changes remain with the assessment owner.
