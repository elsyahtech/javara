# JAVARA Documentation Inventory

## Scope and method

The baseline inventory covers all **65 tracked Markdown files** under `docs/`
at commit `e898410684582c53135d6caf7673c4bcd78f5b9f`: 23 guides, 26 tutorials,
and 16 portal, catalog, reference, assessment, and security-assessment
documents. Five Phase 3 audit working papers and three tutorial pages were
added afterward; the working papers are listed separately below. Since that
baseline, 19 additional Markdown files are now tracked, and this worktree adds
three tutorial pages. The current non-ignored documentation tree therefore
contains 87 Markdown files.

To reproduce the baseline count from the repository root:

```bash
git ls-tree -r --name-only e898410684582c53135d6caf7673c4bcd78f5b9f -- docs \
  | grep -E '\.md$' \
  | wc -l
```

The inventory includes tracked paths ending in `.md` at that commit,
including indexes and historical assessments. It excludes non-Markdown files
and files not tracked at the baseline commit. No separate generated-Markdown
exclusion was applied; any tracked `.md` file at that snapshot would be
included. The five Phase 3 working papers are post-baseline additions, not
silently omitted files.

Metadata was compiled by reading each page's title, stated purpose,
navigation and body, then mapping its topic to the 31 IDs in
[FEATURE-CATALOG.md](FEATURE-CATALOG.md). Feature associations are
navigation-level mappings, not claims that the page completely covers the
feature. Status describes this document's present usefulness, not feature
implementation or security disposition:

- **Active** — current purpose and route remain useful.
- **Outdated** — explicitly historical or tied to a source snapshot that must
  not be used as current guidance.
- **Duplicate** — competing document for the same purpose; none was confirmed
  as a whole-page duplicate in this review.
- **Incomplete** — active but expressly partial, missing its promised scope,
  or lacking required content.
- **Unclear** — purpose/reader/ownership cannot be determined confidently.

The canonical column names the content owner; a tutorial can be active while
its related guide remains canonical. “None” means no direct catalog feature
association, not that the document is unnecessary. The inventory records
review observations; it does not assert that every tutorial was executed.

## Complete document inventory

| Document | Purpose and intended reader | Phase 2 feature IDs | State | Canonical document / ownership |
|---|---|---|---|---|
| [DOCUMENTATION-STRUCTURE.md](DOCUMENTATION-STRUCTURE.md) | Documentation authors: directory roles, reader paths, ownership and change rules. | All 31 | Active | This governance reference |
| [EVIDENCE-STANDARD.md](EVIDENCE-STANDARD.md) | Engineers and assessors: test/evidence terminology and quality gate. | All 31 | Active | This evidence standard |
| [FEATURE-CATALOG.md](FEATURE-CATALOG.md) | Engineers and assessors: source-derived feature IDs and mapping navigation. | All 31 | Active | Canonical feature catalog |
| [README.md](README.md) | All readers: route to user, engineering and assurance material. | All 31 | Active | Documentation portal |
| [assessments/README.md](assessments/README.md) | Assessors: distinguish operational evidence from formal security assessment. | SETUP-001, MODULE-001, TEN-001, DB-001, BACKUP-001 | Active | Assessment index |
| [assessments/functional-operational-testing.md](assessments/functional-operational-testing.md) | Engineers and operators: scenario matrix, deployment scope and navigation to detailed evidence. | SETUP-001, MODULE-001, TEN-001, DB-001, BACKUP-001, APP-001, TIME-001, AUTH-001, USER-001, RBAC-001, IDP-001, IDP-002, TOKEN-001, SESSION-001, COOKIE-001, MFA-001, MFA-002, SVC-001, PWD-001, PWD-002, EMAIL-001, RATE-001, NET-001, CORS-001, PROXY-001, TLS-001, ADMIN-001, API-001, API-002, REQID-001, RISK-001 | Active | Scenario matrix and evidence index |
| [assessments/functional-operational-automated-evidence.md](assessments/functional-operational-automated-evidence.md) | Engineers and assessors: detailed automated test outcomes, limitations and provenance. | All 31 | Active | Automated evidence ledger |
| [assessments/functional-operational-manual-evidence.md](assessments/functional-operational-manual-evidence.md) | Engineers and assessors: detailed manual workflow outcomes, limitations and environment provenance. | All 31 | Active | Manual evidence ledger |
| [database-logical-model.md](database-logical-model.md) | Engineers and data reviewers: logical relational model and data ownership. | DB-001, TEN-001, USER-001, RBAC-001, AUTH-001, SESSION-001, MFA-001, IDP-001, IDP-002 | Active | Canonical logical model |
| [features/README.md](features/README.md) | Existing links/readers: compatibility pointer to the feature catalog. | All 31 | Active | Pointer only; [FEATURE-CATALOG.md](FEATURE-CATALOG.md) owns feature entries |
| [guide/README.md](guide/README.md) | Users and integrators: recommended guide reading order. | All 31 | Active | Guide index |
| [guide/api-usage.md](guide/api-usage.md) | API consumers: endpoints, auth modes, tenant context, request/response behavior and status codes. | AUTH-001, USER-001, RBAC-001, TEN-001, IDP-001, IDP-002, TOKEN-001, SESSION-001, COOKIE-001, MFA-001, MFA-002, SVC-001, ADMIN-001, API-001, API-002 | Active | Canonical endpoint and access-rule reference |
| [guide/application-identity.md](guide/application-identity.md) | Operators: application name, branding, and timezone configuration. | APP-001, TIME-001 | Active | Canonical behavior/configuration |
| [guide/authentication-protection.md](guide/authentication-protection.md) | Operators and engineers: authentication rate limits, suspicious-authentication signals and session protections. | AUTH-001, RATE-001, SESSION-001, RISK-001 | Active | Canonical auth-protection configuration |
| [guide/configuration.md](guide/configuration.md) | Operators: settings-file conventions and links to focused configuration owners. | All 31 | Active | Configuration index; detail belongs to focused guides |
| [guide/database-configuration.md](guide/database-configuration.md) | Operators: PostgreSQL connection/pool, Redis dependency and Flyway startup behavior. | DB-001, RATE-001, SETUP-001 | Active | Canonical database runtime configuration |
| [guide/database-migrations-and-seeding.md](guide/database-migrations-and-seeding.md) | Developers: Flyway migrations, optional example schema/data and safe local use. | DB-001 | Active | Canonical migration and seed guidance |
| [guide/development-and-testing.md](guide/development-and-testing.md) | Contributors: build/test commands and isolated integration-test services. | SETUP-001 and test mappings for all applicable IDs | Active | Canonical development/test commands |
| [guide/email-and-verification.md](guide/email-and-verification.md) | Operators and API users: SMTP, registration verification and duplicate-email outcomes. | EMAIL-001, AUTH-001, RATE-001, MFA-001, IDP-002, RISK-001 | Active | Canonical email/verification behavior |
| [guide/external-idp-integration.md](guide/external-idp-integration.md) | Integrators/operators: provider trust, identity mapping, provisioning and external recovery boundaries. | IDP-001, IDP-002, USER-001, TEN-001, RBAC-001, MFA-001 | Active | Canonical external IdP setup and behavior |
| [guide/getting-started.md](guide/getting-started.md) | New users/operators: install, configure and start a local instance. | SETUP-001, MODULE-001, ADMIN-001, DB-001, RATE-001, TEN-001, TLS-001, PROXY-001, BACKUP-001 | Active | Canonical onboarding entry |
| [guide/initial-admin.md](guide/initial-admin.md) | Operators: bootstrap administrator configuration and disablement. | ADMIN-001 | Active | Canonical bootstrap-admin guidance |
| [guide/jwt-and-sessions.md](guide/jwt-and-sessions.md) | Integrators/operators: issued JWTs, transport, refresh and user session controls. | TOKEN-001, SESSION-001, COOKIE-001, AUTH-001 | Active | Canonical issuer/session configuration |
| [guide/jwt-integration.md](guide/jwt-integration.md) | Downstream API developers: validate JAVARA JWTs and consume JWKS. | TOKEN-001 | Active | Canonical child-API integration |
| [guide/mfa.md](guide/mfa.md) | Operators and client developers: Email OTP/WebAuthn policy, enrollment, recovery hooks and limits. | MFA-001, MFA-002, AUTH-001, RISK-001 | Active | Canonical MFA behavior/policy |
| [guide/network-security.md](guide/network-security.md) | Operators: TLS/mTLS, proxy trust, CORS and browser-cookie network requirements. | NET-001, CORS-001, PROXY-001, TLS-001, COOKIE-001, REQID-001 | Active | Canonical network configuration |
| [guide/password-storage.md](guide/password-storage.md) | Engineers/operators: stored password formats, algorithms and upgrade behavior. | PWD-002, PWD-001, AUTH-001 | Active | Canonical password-storage reference |
| [guide/production-and-adoption.md](guide/production-and-adoption.md) | Evaluators and operators: product limits and prerequisites for production adoption. | All 31 | Active | Adoption boundary summary; topic-specific guides remain canonical |
| [guide/runtime-modules.md](guide/runtime-modules.md) | Operators: feature-module switches and compatible combinations. | MODULE-001, AUTH-001, USER-001, IDP-001, SVC-001, RATE-001, TOKEN-001 | Active | Canonical module selection |
| [guide/service-authentication.md](guide/service-authentication.md) | Integrators/operators: OAuth client credentials, scopes and service-token use. | SVC-001, TOKEN-001, TEN-001 | Active | Canonical service-client behavior/configuration |
| [guide/shared-tenant-onboarding.md](guide/shared-tenant-onboarding.md) | Operators/admins: first shared tenant and built-in/external identity onboarding. | TEN-001, RBAC-001, AUTH-001, IDP-001, IDP-002, ADMIN-001 | Active | Canonical shared onboarding workflow/configuration |
| [guide/tenancy-and-roles.md](guide/tenancy-and-roles.md) | Integrators/admins: SINGLE/SHARED semantics, tenant roles and authorization. | TEN-001, RBAC-001, USER-001, IDP-001, IDP-002 | Active | Canonical tenancy and role reference |
| [guide/troubleshooting.md](guide/troubleshooting.md) | Users/operators: index of known setup, startup, invitation and rate-limit errors. | SETUP-001, TEN-001, IDP-002, DB-001, API-002, RATE-001 | Active | Canonical symptom index; detailed diagnosis and recovery playbooks live in [troubleshoot/](troubleshoot/) |
| [troubleshoot/authentication-rate-limit-429.md](troubleshoot/authentication-rate-limit-429.md) | Operators/testers: diagnose and recover from authentication endpoint `429` responses. | RATE-001, AUTH-001, EMAIL-001 | Active | Recovery guidance for shared registration/verification IP bucket and local testing |
| [security/assessment/README.md](security/assessment/README.md) | Assessors: formal security-assessment status and record navigation. | AUTH-001, SESSION-001, TEN-001, IDP-001, MFA-001, MFA-002, PWD-001, PWD-002, RATE-001, TLS-001 | Active | Security-assessment index |
| [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md) | Assessors: historical and evolving V6/V7 requirement evidence. | AUTH-001, SESSION-001, COOKIE-001, MFA-001, MFA-002, PWD-001, PWD-002, RISK-001 | Outdated | Retain as historical assessment evidence; refresh current-source review only with assessor approval |
| [security/assessment/evidence-ledger.md](security/assessment/evidence-ledger.md) | Assessors: evidence IDs, sources, scope and provenance limitations. | AUTH-001, SESSION-001, IDP-001, MFA-001, PWD-001, EMAIL-001, TEN-001, RBAC-001 | Active | Canonical security evidence ledger |
| [security/assessment/preparation-checklist.md](security/assessment/preparation-checklist.md) | Engineering/customer/operations owners: evidence required for the planned ASVS assessment. | All security-relevant IDs | Active | Assessment preparation checklist; it is a collection request, not a result |
| [security/assessment/repository-inventory.md](security/assessment/repository-inventory.md) | Assessors: preliminary source evidence tied to an earlier pinned baseline. | AUTH-001, SESSION-001, TEN-001, DB-001, MFA-001, PWD-001 | Outdated | Historical baseline inventory; current source map is [FEATURE-CATALOG.md](FEATURE-CATALOG.md) |
| [security/assessment/scope.md](security/assessment/scope.md) | Assessors: assessment boundary, source baseline and limitations. | All security-relevant IDs | Active | Canonical formal assessment scope |
| [security/assessment/tenant-model.md](security/assessment/tenant-model.md) | Assessors/engineers: tenant and role security model. | TEN-001, RBAC-001, USER-001, IDP-001, IDP-002 | Active | Canonical security-model explanation; operational behavior is in tenancy guides |
| [security/asvs-matrix.md](security/asvs-matrix.md) | Assessors: 345-requirement ASVS working matrix and disposition status. | All security-relevant IDs | Incomplete | Canonical ASVS checklist, not a pass claim |
| [tutorial/README.md](tutorial/README.md) | Users and integrators: tutorial workflow index and evidence boundary. | All 31 | Active | Tutorial index |
| [tutorial/account-lifecycle.md](tutorial/account-lifecycle.md) | API users: register, verify and recover an account. | AUTH-001, EMAIL-001, PWD-001 | Active | Executable workflow; behavior owned by auth/email guides |
| [tutorial/application-identity.md](tutorial/application-identity.md) | Operators: change application branding and timezone. | APP-001, TIME-001 | Active | Executable workflow; configuration owned by application identity guide |
| [tutorial/browser-cookie-authentication.md](tutorial/browser-cookie-authentication.md) | Browser developers: cookie transport, CORS and CSRF request workflow. | COOKIE-001, TOKEN-001, CORS-001, AUTH-001 | Active | Executable workflow; protocol owned by JWT/network guides |
| [tutorial/child-api-jwt.md](tutorial/child-api-jwt.md) | Downstream API developers: validate access tokens through JWKS. | TOKEN-001 | Active | Executable workflow; claims owned by JWT integration guide |
| [tutorial/database-backups.md](tutorial/database-backups.md) | Operators: configure/run backup and inspect a result. | BACKUP-001, DB-001 | Incomplete | Workflow only; no canonical backup/restore operations guide exists |
| [tutorial/database-connection.md](tutorial/database-connection.md) | Operators: connect to existing PostgreSQL and apply schema. | DB-001, SETUP-001 | Active | Executable workflow; settings owned by database configuration guide |
| [tutorial/database-migrations.md](tutorial/database-migrations.md) | Developers: apply optional products migration and seed data locally. | DB-001 | Active | Executable workflow; migration policy owned by migration guide |
| [tutorial/external-idp.md](tutorial/external-idp.md) | Integrators: configure and test external IdP token validation/bootstrap. | IDP-001, USER-001, TOKEN-001 | Active | Covers single-mode bootstrap; does not execute invitation/recovery IDP-002 workflow |
| [tutorial/first-run.md](tutorial/first-run.md) | New users: install local services, start JAVARA, and check the root response. | SETUP-001, DB-001, API-001 | Active | Beginner local startup workflow; optional database identity check |
| [tutorial/first-api-workflow.md](tutorial/first-api-workflow.md) | New users: sign in as ADMIN, create a USER, and make the first authenticated API request. | ADMIN-001, AUTH-001, USER-001, TOKEN-001 | Active | Primary authenticated API walkthrough; requires First Run |
| [tutorial/understanding-access.md](tutorial/understanding-access.md) | New users: compare allowed and denied requests, then verify logout revocation. | AUTH-001, RBAC-001, SESSION-001 | Active | Follow-up to the first authenticated API request |
| [tutorial/public-registration.md](tutorial/public-registration.md) | New users: register an account and verify its email address. | AUTH-001, EMAIL-001 | Active | Optional SMTP-backed account workflow |
| [tutorial/first-tenant-workflow.md](tutorial/first-tenant-workflow.md) | Operators/admins: create tenant, accept invitation and call scoped API. | TEN-001, AUTH-001, RBAC-001 | Active | Executable shared-mode workflow; setup rules owned by shared onboarding guide |
| [tutorial/identity-management.md](tutorial/identity-management.md) | Integrators: retain user management while local auth is disabled. | MODULE-001, USER-001, IDP-001 | Active | Executable workflow; module semantics owned by runtime modules guide |
| [tutorial/inbound-mtls.md](tutorial/inbound-mtls.md) | Operators: require trusted client certificates on inbound HTTPS. | TLS-001 | Active | Executable workflow; server TLS policy owned by network guide |
| [tutorial/initial-admin.md](tutorial/initial-admin.md) | Operators: disable bootstrap creation after initial provisioning. | ADMIN-001 | Active | Executable workflow; admin policy owned by initial-admin guide |
| [tutorial/mfa-email-otp.md](tutorial/mfa-email-otp.md) | Users/client developers: enroll and use Email OTP. | MFA-001, AUTH-001, EMAIL-001 | Active | Executable workflow; MFA policy owned by MFA guide |
| [tutorial/password-hash-upgrade.md](tutorial/password-hash-upgrade.md) | Developers: demonstrate legacy hash upgrade after login. | PWD-002, AUTH-001 | Active | Executable workflow; storage policy owned by password-storage guide |
| [tutorial/password-policy-datasets.md](tutorial/password-policy-datasets.md) | Operators: replace sample password-policy datasets. | PWD-001 | Active | Executable workflow; policy owned by authentication-protection guide |
| [tutorial/rate-limits.md](tutorial/rate-limits.md) | Operators: trigger and inspect a local authentication limit. | RATE-001 | Active | Executable workflow; behavior owned by authentication-protection guide |
| [tutorial/reverse-proxy.md](tutorial/reverse-proxy.md) | Operators: configure and verify forwarded headers behind a trusted proxy. | PROXY-001 | Active | Executable workflow; trust model owned by network guide |
| [tutorial/roles-and-permissions.md](tutorial/roles-and-permissions.md) | Admins: create/assign role and verify access changes. | RBAC-001, USER-001, TEN-001 | Active | Executable workflow; permission model owned by tenancy and roles guide |
| [tutorial/runtime-module-selection.md](tutorial/runtime-module-selection.md) | Operators: select built-in/external-auth module profiles. | MODULE-001, AUTH-001, USER-001, IDP-001, SVC-001, RATE-001 | Active | Executable workflow; module contract owned by runtime modules guide |
| [tutorial/service-clients.md](tutorial/service-clients.md) | Integrators: issue and request a client-credentials token. | SVC-001, TOKEN-001 | Active | Executable workflow; protocol owned by service-authentication guide |
| [tutorial/session-management.md](tutorial/session-management.md) | Users/client developers: refresh and revoke a session. | SESSION-001, TOKEN-001 | Active | Executable workflow; session policy owned by JWT/session guide |
| [tutorial/suspicious-authentication.md](tutorial/suspicious-authentication.md) | Operators/testers: trigger risk step-up with a disposable account. | RISK-001, AUTH-001, MFA-001, EMAIL-001 | Active | Executable workflow; policy owned by authentication-protection guide |
| [tutorial/tls-https.md](tutorial/tls-https.md) | Operators: configure local HTTPS and test endpoint. | TLS-001 | Active | Executable workflow; TLS policy owned by network guide |
| [tutorial/webauthn-passkeys.md](tutorial/webauthn-passkeys.md) | Browser developers: perform WebAuthn enrollment and login. | MFA-002, MFA-001, COOKIE-001 | Active | Workflow exists; no recorded full browser/authenticator E2E verification |

## Phase 3 audit working papers

These pages were created after the 65-file baseline above and are included in
the current documentation tree. They are working audit artifacts; feature
status and evidence claims remain owned by the catalog and assessment records.

| Document | Purpose and intended reader | Phase 2 feature IDs | State | Canonical document / ownership |
|---|---|---|---|---|
| [DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md) | Engineers and auditors: document inventory and snapshot method. | All 31 | Active | This inventory |
| [DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md) | Engineers and auditors: bounded source-to-documentation findings. | All 31 | Active | This consistency assessment |
| [DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md) | Documentation owners: topic/subtopic responsibility map. | All 31 | Active | This ownership map |
| [DOCUMENTATION-GAP-ANALYSIS.md](DOCUMENTATION-GAP-ANALYSIS.md) | Engineers and owners: prioritized documentation gaps. | All 31 | Active | This gap analysis |
| [DOCUMENTATION-RESTRUCTURE-PLAN.md](DOCUMENTATION-RESTRUCTURE-PLAN.md) | Maintainers and content owners: approval-gated consolidation proposal. | All 31 | Active | This restructure proposal |

## Material caveats

- The catalog currently has 31 distinct feature IDs and separate feature,
  normalized mapping and configuration tables. The mapping is not a claim that
  every guide, tutorial, deployment path, or test run is complete.
- The two `Outdated` security documents are historical inputs, not current
  source-of-truth indexes. Their historical evidence must not be deleted or
  silently rewritten. Any refreshed formal disposition needs assessor review.
- `Incomplete` tutorial/assessment states mean the missing scope is explicit;
  existence of a tutorial is not evidence that it ran.
- Some security-assessment pages intentionally repeat high-level status for
  different readers. They are not candidates for consolidation without
  assessor approval.
