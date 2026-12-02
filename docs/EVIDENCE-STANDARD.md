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
or a play-by-play report.

```text
### Verification notes
- Feature ID: <stable catalog ID>
- Coverage: <unit / integration / local E2E / staging>
- Confirmed behavior: <what succeeded or was correctly rejected>
- Test reference: <class, method, command, or evidence ID>
- Build and environment: <commit SHA if known; profile and dependencies>
- Limits: <what this result does not establish>
```

In a user-facing guide, keep the prose focused on confirmed behavior and
troubleshooting advice; link the evidence ID or assessment for provenance.
If a SHA, test command, profile, or result artifact was not retained, say
`not recorded` rather than infer it from the current checkout.

## Evidence identifiers and provenance

- Keep all historical IDs such as `AUTO-E006`, `MAN-E007`, and `OPS-MAN-001`;
  never reuse or silently renumber them.
- New feature-specific evidence may use `EV-<FEATURE-ID>-NNN`, for example
  `EV-TEN-001-001`. Link it from the feature catalog and the relevant
  assessment.
- Record the date, exact command or manual workflow, test count/result when
  applicable, commit SHA or `not recorded`, configuration profile, and
  environment class (`local`, `staging`, or `production`).
- Preserve failures and corrections as separate observations. A later pass
  does not erase the earlier failure; state which code/configuration was
  retested.
- Store only sanitized results. Never document passwords, access/refresh
  tokens, OTPs, private keys, personal email addresses, raw IP addresses, or
  customer data.

## Evidence status

Use distinct values rather than a single “tested” badge:

- `Coverage mapped`: test code is linked.
- `Run passed`: the recorded run passed; include its scope and build binding.
- `Observed locally`: manual behavior was reported; say whether the build is
  pinned.
- `Evidence incomplete`: there is a result, but important provenance or scope
  is missing.
- `No evidence recorded`: no result was found in the records reviewed; this
  does not imply the feature is broken.

Never describe a feature as “verified” without stating the verified path and
environment. Never mark an ASVS requirement `Pass` based only on feature
implementation, test-class existence, or local smoke testing.

## Quality gate for feature changes

For each change, review and update as applicable:

1. The canonical guide for behavior/configuration and troubleshooting.
2. The tutorial for user-executable steps and expected outcomes.
3. The Feature Catalog for implementation, tests, and documentation links.
4. Functional/operational evidence for new run results and limits.
5. The ASVS assessment only when security requirement evidence or disposition
   changes.

Do not add duplicate paragraphs to multiple documents; link to the canonical
explanation and keep each evidence note scoped to its claim.
