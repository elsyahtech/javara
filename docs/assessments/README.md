# JAVARA Functional and Operational Assessments

This directory records whether the user-facing workflows and operational
procedures documented in the tutorials have been exercised. It covers
installation, setup, startup, migrations, tenant onboarding, runtime module
selection, and operational procedures.

This is not the OWASP ASVS assessment and does not declare security
requirements passed. Security findings and requirement-level evidence remain
in the [security assessment](../security/assessment/README.md) and
[ASVS matrix](../security/asvs-matrix.md).

## Assessment records

- [Feature catalog](../FEATURE-CATALOG.md): code-derived navigation across
  implemented features, implementation entry points, guides, tutorials, tests,
  and evidence.
- [Functional and operational scenario matrix](functional-operational-testing.md):
  indexes unit, integration, manual, and deployment/environment scenarios and
  links to the detailed evidence records.
- [Automated evidence ledger](functional-operational-automated-evidence.md):
  records automated test outcomes, limitations, and source/build provenance.
- [Manual evidence ledger](functional-operational-manual-evidence.md):
  records local workflows and operational observations, including their
  limitations and environment provenance. Missing evidence for a specific
  scenario does not mean unit or integration tests do not exist; see the
  [Feature Catalog](../FEATURE-CATALOG.md) for mapped test locations.

## How to read evidence status

Each evidence record should separate three dimensions:

- **Automated-test mapping** (`test_coverage`): `mapped`, `partial`, or
  `not_mapped` for test sources associated with the stated scope.
- **Observed execution result** (`execution_result`): `passed`, `failed`,
  `not_run`, or `not_recorded` for the named check. `passed` means the named
  check completed successfully; it does not claim that every feature or
  security requirement was tested. `not_recorded` means the records do not establish the
  outcome; it must not be silently changed to `not_run`.
- **Evidence provenance** (`evidence_quality`): `reproducible`, `incomplete`,
  `unpinned`, or `no_evidence`, describing source/build traceability and
  retained artifacts, not test completion.

These values do not replace one another. For example, a local workflow may
have mapped automated tests, a reported passing manual observation, and
incomplete evidence because the source SHA or raw result was not retained.
See the [Evidence Standard](../EVIDENCE-STANDARD.md) for definitions and
recording rules.

## Three test forms for audit

Present evidence under the test form it actually represents:

| Test form | What it establishes | How to read its status |
|---|---|---|
| Unit, integration, and other automated tests | Behavior exercised by automated test code and its recorded run | `mapped`, `partial`, and `not_mapped` describe automated-test mapping only; execution result is recorded separately. |
| Local test | A workflow or endpoint exercised against the locally running application | `completed / passed` means the reported local check finished and its expected result was observed. |
| Real-infrastructure test | A test against the actual or agreed staging/production-like infrastructure and its real dependencies | Record its own result and environment. If no result is recorded, that says nothing about whether a separate local test passed. |

For example, [`OPS-MAN-023`](functional-operational-manual-evidence.md#ops-man-023)
records the local logout check as
`completed / passed`: logout returned `200`, then the same session was denied
by the session-list endpoint with `401`. Its `partial` automated-test mapping
does not downgrade that local result. Real-infrastructure evidence is a
separate category and is not implied by this local observation.

**A status of `incomplete` under Evidence quality does not mean the user's test
was unfinished or failed.** `Execution result: passed` records that the named
check succeeded. `Test coverage: partial` describes how much automated test
source is mapped to that scope; it does not describe whether a reported manual
workflow was completed. Evidence quality describes traceability and retained
artifacts only.

Tutorials describe how to run a workflow and what to expect. This assessment
records what has actually been tested. Keep test credentials, email addresses,
tokens, OTPs, private keys, and customer data out of both.