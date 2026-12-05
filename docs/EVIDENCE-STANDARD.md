# JAVARA Test Evidence Standard

## Purpose

This standard makes test knowledge discoverable and trustworthy without
turning feature documentation into a chronological test report. Evidence
acknowledges what behavior was actually exercised, points to reproducible
test sources where available, and states its limits.

## Keep these claims separate

| Claim | What it means | What it does not mean |
|---|---|---|
| Implemented | A source-code entry point for the capability exists. | The feature is complete, enabled, tested, secure, or production-ready. |
| Test coverage exists | Unit, integration, or end-to-end test code exercises named cases. | The test passed in the current build. |
| Test run passed | A recorded command/result passed for a specific code/configuration state. | Every feature path passed or an ASVS requirement passed. |
| Observed locally | A person exercised the named behavior in a local environment. | The behavior is reproducible on another build or works in staging/production. |
| Verified | The scope, expected behavior, build, and environment are sufficiently identified for the stated claim. | The feature is universally verified outside that scope. |
| ASVS `Pass` | The assessor has determined that the exact requirement is met and recorded the rationale in the security assessment. | A developer test or local smoke test by itself is sufficient. |

Implementation state, test coverage, run outcome, evidence quality, and ASVS
disposition must be tracked separately.

## State the test boundary explicitly

When an external service is involved, separate the result of application tests
from a test against the real provider:

- Say which unit or integration tests passed and whether dependencies were
  mocked, run in-process, or supplied by Testcontainers.
- If a real provider or deployment was not exercised, name it precisely—for
  example, “External IdP live-provider E2E not run”—instead of saying the
  feature was “not tested.”
- A passing local unit/integration run is evidence for its stated scope. It
  does not prove live-provider interoperability, production configuration, or
  behavior outside the tested scenarios.
- Conversely, the absence of a live-provider test does not erase existing
  unit/integration coverage or its recorded passing result.

## Where evidence belongs

- **Feature behavior and user knowledge:** add a short “Verification notes”
  section to the feature's canonical guide when the result changes or confirms
  how a user operates the feature. Keep the note useful, not report-like.
- **Feature-to-code/test/evidence navigation:** update the matching entry in
  [FEATURE-CATALOG.md](FEATURE-CATALOG.md).
- **Cross-feature workflow status:** update
  [functional and operational assessments](assessments/README.md). This is an
  index and summary, not a duplicate narrative of every test run.
- **ASVS requirement claims:** update the corresponding record under
  [security/assessment](security/assessment/README.md), retaining the formal
  requirement disposition and assessor limitations.
- **Test implementation:** tests remain next to source in `src/test/` or in
  the relevant script test suite. Documentation links to tests; it does not
  copy test code.

Tutorials describe steps and expected results. Do not write that a tutorial
was tested merely because it exists.

## Verification note format

Use a concise acknowledgement of the behavior learned. Avoid raw transcripts
or a play-by-play report. YAML is not required. Use this lightweight Markdown
shape for new or updated evidence, including only fields that apply:

```text
### Verification notes
- Evidence ID: <stable evidence ID>
- Feature ID: <stable catalog ID>
- Verification: <unit / integration / manual / deployment/environment> — <result>; <date>
- Build/environment: <commit SHA or not recorded; profile and environment class>
- Scope: confirmed <behavior>; not verified <relevant boundary>
- Reference: <class, method, command, or canonical evidence record>
```

In a user-facing guide, keep the prose focused on confirmed behavior and
troubleshooting advice; link the evidence ID or assessment for provenance.
Do not duplicate a full run report across documents: keep the canonical result
in its assessment and link to it from the guide/catalog. If a SHA, command,
profile, or result artifact is unavailable, say `not recorded` rather than
infer it from the current checkout. Do not reconstruct missing metadata for
historical evidence without a source record.

## Evidence identifiers and provenance

- Keep all historical IDs such as `AUTO-E006`, `MAN-E007`, and `OPS-MAN-001`;
  never reuse or silently renumber them.
- New feature-specific evidence may use `EV-<FEATURE-ID>-NNN`, for example
  `EV-TEN-001-001`. Link it from the feature catalog and the relevant
  assessment.
- For new evidence, capture its ID, feature ID, verification type, result,
  date, scope, and environment class (`local`, `staging`, or `production`).
  Deployment/environment verification should identify the deployment topology
  and distinguish representative deployment results from local/container tests.
  Add the exact command or manual workflow, test count, commit SHA, profile,
  and relevant dependency details when available; mark unknown values
  `not recorded`.
- For important manual runs, retain one canonical record with the fields below.
  An assessment row may link to that record rather than repeat shared metadata,
  but the link must resolve to a durable evidence ID or document location.

```text
Evidence ID and scenario:
Date/time and time zone:
Tester (person or automated runner):
Expected result:
Execution status (completed / not_run / not_recorded):
Execution result (passed / failed / partial / not_recorded):
Actual result:
Run mode and steps:
Source commit SHA; if the worktree is dirty, source/build-input fingerprint:
JAR SHA-256 (when testing a built JAR):
Environment/runtime:
Database state (engine/version/profile and relevant pre/postcondition):
Tenancy mode (SINGLE / SHARED / not applicable):
Relevant effective configuration (non-secret values only):
Sanitized request and response:
Postcondition/state check (when the scenario changes data):
Limitations or fields not recorded:
```

- Record the person or automated runner that performed the check. If the
  tester is not retained, mark it `not recorded`; do not infer an identity.
- A JAR checksum identifies the tested binary but does not by itself identify
  the source used to build it. Record both the source revision/fingerprint and
  JAR SHA-256 when testing a built JAR. For a dirty worktree, use a retained
  source/build-input fingerprint; a base commit alone is not an exact source
  pin.
- Record the database engine/version, test profile, and tenancy mode when
  relevant. Record only non-secret effective settings needed to interpret the
  result; never include connection strings, credentials, or raw configuration
  files.
- Summarize request and response fields needed to establish the result, with
  identifiers and sensitive values sanitized. For mutations, include the
  expected and observed state after the request. Do not retain raw transcripts
  merely to prove a status code.
- Preserve failures and corrections as separate observations. A later pass
  does not erase the earlier failure; state which code/configuration was
  retested.
- Store only sanitized results. Never document passwords, access/refresh
  tokens, OTPs, private keys, personal email addresses, raw IP addresses, or
  customer data.
- Do not infer missing metadata for historical runs. Mark it `not recorded`;
  classify provenance as `incomplete` when material source, environment,
  result, or configuration details are absent.

## Evidence status dimensions

Never collapse test coverage, execution status, execution result, and evidence
quality into a single status. Record each dimension independently and scope it
to a named feature, scenario, and evidence reference:

| Dimension | Allowed values | Meaning |
|---|---|---|
| `test_coverage` | `mapped`, `partial`, `not_mapped` | Whether relevant automated test sources are linked for the stated scope. `mapped` means locations are identified, not that coverage is complete. |
| `execution_status` | `completed`, `not_run`, `not_recorded` | Whether the check was executed. Use `not_run` only when records explicitly confirm it was not executed; use `not_recorded` when execution status is unknown or not retained. |
| `execution_result` | `passed`, `failed`, `partial`, `not_recorded` | Outcome of an executed check. Use `partial` when only part of the stated workflow or its expected cases completed; use `not_recorded` when the outcome is unknown or not retained. |
| `evidence_quality` | `reproducible`, `incomplete`, `unpinned`, `no_evidence` | Provenance and repeatability of the result. `no_evidence` means no result was found for the stated scope; it says nothing about test-source coverage. |

Use the most specific scope supported by the record. A passing run for selected
cases does not make the entire feature `passed`; state the cases and evidence
reference. For a check known not to have run, record
`execution_status: not_run` and `execution_result: not_recorded`. If records
do not establish whether it ran, use `not_recorded` for execution status
instead. A manual observation may have `execution_status: completed` and
`execution_result: passed` while `test_coverage: not_mapped` if no automated
test source is linked to that workflow.

Evidence-quality values are mutually exclusive summaries:

- `reproducible`: the source/build, exact command or manual steps, environment,
  and sanitized result are retained well enough to repeat the check.
- `unpinned`: the scope, command/steps, environment, and result are recorded,
  but no immutable source/build identifier is available.
- `incomplete`: other material scope, result, environment, or provenance
  details are missing; use this instead of `unpinned` when missing details go
  beyond the source/build binding.
- `no_evidence`: no result was found for the stated scope in the records
  reviewed.

Example:

```yaml
test_coverage: mapped
execution_status: completed
execution_result: passed
evidence_quality: unpinned
source_sha: not_recorded
environment: local
evidence_ref: OPS-AUTO-003
scope: project regression suite; not a per-feature verification
```

Keep the evidence reference and scope beside the dimensions. A missing run
record is not proof that a test was never run, and a passing test or local
observation is not an ASVS `Pass`.

Never describe a feature as “verified” without stating the verified path and
environment. Never mark an ASVS requirement `Pass` based only on feature
implementation, test-class existence, or local smoke testing.

## Quality gate for feature changes

For every feature change, review the five documentation areas below and record
`Updated`, `Reviewed — no change`, or `Not applicable — <reason>` for each in
the change review. This is an applicability check; it does not require editing
all five areas for every change. If a needed document or verification is
missing, record the gap rather than marking it not applicable.
See [Documentation Structure](DOCUMENTATION-STRUCTURE.md) for the canonical
ownership rules and a reusable review-record table.

1. **Guide:** check the canonical behavior, configuration, API semantics, and
   troubleshooting page.
2. **Tutorial:** check affected executable workflows, prerequisites, and
   expected results. Do not claim a tutorial was verified unless its steps
   were actually run and recorded.
3. **Reference:** check the relevant API, configuration, and data-model
   reference pages.
4. **Feature Catalog:** check source entry points, test mappings, documentation
   links, evidence references, and known gaps for the affected feature.
5. **Evidence ledger:** check the
   [security assessment evidence ledger](security/assessment/evidence-ledger.md)
   when security evidence changes, plus the relevant functional/operational
   evidence record when its result or scope changes. Record only checks
   actually run and preserve provenance.

Also:

6. Update the ASVS assessment only when requirement evidence or disposition
   changes, and follow its assessment-owner approval process.
7. Check changed Markdown relative links and anchors. Run
   `python3 tools/validate_doc_links.py` and
   `python3 -m unittest discover -s tools/tests -v` from the repository root
   to check the full `docs/` tree and the helper's focused regression suite.
8. Cross-check configuration names/defaults, endpoint paths and HTTP methods,
   authorization boundaries, migration/deployment instructions, and error
   behavior against production source and relevant tests.

Do not add duplicate paragraphs to multiple documents; link to the canonical
explanation and keep each evidence note scoped to its claim.

This is a required review gate, not an automated CI check. The repository has
a local link/anchor helper, but it is not part of `make test` or the checked-in
GitHub Actions configuration, and it does not validate source claims. Until CI
integration is approved, run and record the helper manually alongside source/
test references and any unverified tutorial steps; never report an unrun check
as passing.
