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
- [Functional and operational test evidence](functional-operational-testing.md):
  records automated/local operational test results, limitations, and
  workflows for which no result is recorded for the specific operational
  scenario or environment. This is not a claim that unit or integration tests
  do not exist; see the [Feature Catalog](../FEATURE-CATALOG.md) for mapped
  test locations and run references.

## How to read evidence status

Each evidence record should separate three dimensions:

- **Test coverage:** `mapped`, `partial`, or `not_mapped` for test sources
  associated with the stated scope.
- **Execution result:** `passed`, `failed`, `not_run`, or `not_recorded` for
  the named check. `not_recorded` means the records do not establish the
  outcome; it must not be silently changed to `not_run`.
- **Evidence quality:** `reproducible`, `incomplete`, `unpinned`, or
  `no_evidence`, describing provenance and repeatability.

These values do not replace one another. For example, a local workflow may
have mapped automated tests, a reported passing manual observation, and
incomplete evidence because the source SHA or raw result was not retained.
See the [Evidence Standard](../EVIDENCE-STANDARD.md) for definitions and
recording rules.

Tutorials describe how to run a workflow and what to expect. This assessment
records what has actually been tested. Keep test credentials, email addresses,
tokens, OTPs, private keys, and customer data out of both.