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

## How to read test status

- **Automated regression passed**: the named automated command passed for the
  recorded run; it does not prove that every tutorial step works.
- **Observed locally**: a local workflow was reported as exercised. Unless a
  source SHA and retained artifact are stated, it is not reproducible evidence
  tied to a particular build.
- **Partial**: only the stated configuration or path was exercised.
- **No evidence recorded**: a tutorial or implementation exists, but no
  completed result for the stated workflow/environment was found in the
  records reviewed. This does not mean that no unit/integration test exists or
  that the feature is broken.

Tutorials describe how to run a workflow and what to expect. This assessment
records what has actually been tested. Keep test credentials, email addresses,
tokens, OTPs, private keys, and customer data out of both.