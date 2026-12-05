# JAVARA Documentation Portal

Choose a path by what you need to do. The documentation describes the current
JAVARA implementation; it does not imply that every feature is complete or
production-ready.

## User — Use JAVARA

For developers adopting JAVARA in an application:

1. Start with [Getting started](guide/getting-started.md).
2. Follow the [first authenticated API workflow](tutorial/first-api-workflow.md)
   or choose a workflow from the [tutorial index](tutorial/README.md).
3. Use the [Guide index](guide/README.md) for API behavior, configuration,
   authentication, database setup, and troubleshooting.

## Engineer — Build and integrate

For JAVARA developers and integrators:

- Browse implemented code areas from the
  [Feature Catalog](FEATURE-CATALOG.md).
- Use [Development and testing](guide/development-and-testing.md) for builds,
  automated tests, and isolated integration-test services.
- Refer to the [database logical model](database-logical-model.md), focused
  guides, and tutorials when changing or integrating a feature.
- Read [Documentation structure](DOCUMENTATION-STRUCTURE.md) before adding or
  reorganizing documentation.

## Auditor — Verify and assess

For security, quality, and operational assurance:

- Review the [functional and operational scenario matrix](assessments/functional-operational-testing.md)
  and its [automated](assessments/functional-operational-automated-evidence.md)
  and [manual](assessments/functional-operational-manual-evidence.md) evidence
  ledgers for installation, setup, and workflow observations.
- Use the [evidence standard](EVIDENCE-STANDARD.md) to interpret what
  implemented, tested, locally observed, and verified mean.
- Review the separate [security assessment records](security/assessment/README.md)
  and [OWASP ASVS v5.0.0 matrix](security/asvs-matrix.md).

## How to navigate

The [Feature Catalog](FEATURE-CATALOG.md) is the code-derived map from
implementation areas to guides, tutorials, automated tests, and evidence.
Guides explain behavior and configuration; tutorials provide executable steps
and expected outcomes; assessment records summarize verification and limits.
The [documentation structure](DOCUMENTATION-STRUCTURE.md) defines ownership
and how these sources should stay consistent.

For the Phase 3 documentation audit, see the
[complete inventory](DOCUMENTATION-INVENTORY.md),
[source consistency assessment](DOCUMENTATION-CONSISTENCY.md),
[topic ownership map](DOCUMENTATION-OWNERSHIP.md),
[31-feature gap crosswalk](DOCUMENTATION-GAP-ANALYSIS.md), and
[controlled restructure proposal](DOCUMENTATION-RESTRUCTURE-PLAN.md). Phase 4
analysis and the [remediation decision register](DOCUMENTATION-REMEDIATION-DECISIONS.md)
record findings and dispositions; they do not authorize moving or
consolidating existing pages.

See [Project Governance](PROJECT-GOVERNANCE.md) for the current role
assignments and open contributor positions.

JAVARA is a starter service, not a complete identity or business platform.
Security and operational evidence for a local environment does not establish
production readiness.

The root [project README](../README.md) remains the repository entry point.
If documentation disagrees with code or tests, record the mismatch and update
the canonical feature documentation.
