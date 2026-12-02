# Documentation Topic Ownership

## Ownership rule

This is a non-destructive ownership map. **Canonical** pages own behavior,
configuration, API contracts, or formal assessment claims. **Reference** pages
index or summarize and should link to that owner. **Tutorial** pages own
step-by-step runnable workflows, not the underlying policy. **Operations**
pages record operational process/evidence. **Compatibility pointer** preserves
an older path without duplicating content. No existing documents are moved,
renamed, deleted, or broadly consolidated by this audit.

The [Feature Catalog](FEATURE-CATALOG.md) owns feature IDs and cross-links,
not the narrative explanation of each behavior. The [documentation portal
README](README.md) owns reader routing; the guide and tutorial indexes own
their respective navigation. The [Evidence Standard](EVIDENCE-STANDARD.md)
owns evidence semantics; assessment records own actual result and scope.

## Canonical topic map

| Topic / Phase 2 IDs | Canonical owner | Reference, tutorial, operations, or compatibility roles |
|---|---|---|
| Installation/setup — SETUP-001 | [guide/getting-started.md](guide/getting-started.md) | [guide/README.md](guide/README.md), [tutorial/first-api-workflow.md](tutorial/first-api-workflow.md), setup commands in [assessments/functional-operational-testing.md](assessments/functional-operational-testing.md) |
| Runtime modules — MODULE-001 | [guide/runtime-modules.md](guide/runtime-modules.md) | [guide/configuration.md](guide/configuration.md), [tutorial/runtime-module-selection.md](tutorial/runtime-module-selection.md), [tutorial/identity-management.md](tutorial/identity-management.md) |
| App name / timezone — APP-001, TIME-001 | [guide/application-identity.md](guide/application-identity.md) | [tutorial/application-identity.md](tutorial/application-identity.md); setup guide may link but should not restate property behavior |
| Auth account lifecycle — AUTH-001 | [guide/api-usage.md](guide/api-usage.md) for routes/contract; [guide/email-and-verification.md](guide/email-and-verification.md) for verification-specific behavior | [guide/authentication-protection.md](guide/authentication-protection.md) for protection policy; account lifecycle and first API tutorials are workflow examples |
| User/identity-management APIs — USER-001 | [guide/api-usage.md](guide/api-usage.md) for endpoints and access; [guide/runtime-modules.md](guide/runtime-modules.md) for module enablement | [tutorial/identity-management.md](tutorial/identity-management.md) |
| Roles/permissions — RBAC-001 | [guide/tenancy-and-roles.md](guide/tenancy-and-roles.md) | [guide/api-usage.md](guide/api-usage.md) endpoint pointer; [tutorial/roles-and-permissions.md](tutorial/roles-and-permissions.md); role seeds in [guide/database-migrations-and-seeding.md](guide/database-migrations-and-seeding.md) are examples only |
| SINGLE/SHARED tenancy — TEN-001 | [guide/tenancy-and-roles.md](guide/tenancy-and-roles.md) for model and authorization | [guide/shared-tenant-onboarding.md](guide/shared-tenant-onboarding.md) owns onboarding procedure; [tutorial/first-tenant-workflow.md](tutorial/first-tenant-workflow.md); operational evidence remains in assessment |
| External IdP validation/identity links — IDP-001 | [guide/external-idp-integration.md](guide/external-idp-integration.md) | [guide/api-usage.md](guide/api-usage.md) endpoint reference; [tutorial/external-idp.md](tutorial/external-idp.md) bootstrap workflow |
| External IdP invitations/recovery — IDP-002 | [guide/external-idp-integration.md](guide/external-idp-integration.md) for behavior; [guide/api-usage.md](guide/api-usage.md) for routes | No dedicated invitation/recovery tutorial; existing shared-tenant tutorial is not a substitute for provider recovery. Proposed addition requires owner approval. |
| JWT issuance/JWKS/downstream validation — TOKEN-001 | [guide/jwt-and-sessions.md](guide/jwt-and-sessions.md) for JAVARA issuer; [guide/jwt-integration.md](guide/jwt-integration.md) for child API | [tutorial/child-api-jwt.md](tutorial/child-api-jwt.md), service/external-auth guides link rather than duplicate validation contract |
| Session lifecycle — SESSION-001 | [guide/jwt-and-sessions.md](guide/jwt-and-sessions.md) | [guide/api-usage.md](guide/api-usage.md) route reference; [tutorial/session-management.md](tutorial/session-management.md); assessment records actual evidence |
| Browser cookies/CSRF — COOKIE-001 | [guide/network-security.md](guide/network-security.md) for browser/network constraints; [guide/jwt-and-sessions.md](guide/jwt-and-sessions.md) for token transport | [tutorial/browser-cookie-authentication.md](tutorial/browser-cookie-authentication.md) is the workflow; avoid parallel protocol descriptions |
| Email OTP/policy — MFA-001 | [guide/mfa.md](guide/mfa.md) | [guide/email-and-verification.md](guide/email-and-verification.md) owns SMTP delivery; [tutorial/mfa-email-otp.md](tutorial/mfa-email-otp.md) |
| WebAuthn/passkeys — MFA-002 | [guide/mfa.md](guide/mfa.md) | [tutorial/webauthn-passkeys.md](tutorial/webauthn-passkeys.md); full browser/provider execution is not established by tutorial presence |
| Service-client auth — SVC-001 | [guide/service-authentication.md](guide/service-authentication.md) | [tutorial/service-clients.md](tutorial/service-clients.md); [guide/runtime-modules.md](guide/runtime-modules.md) owns compatibility/enablement |
| Password policy datasets — PWD-001 | [guide/authentication-protection.md](guide/authentication-protection.md) | [tutorial/password-policy-datasets.md](tutorial/password-policy-datasets.md); production dataset suitability is an operations/assurance concern |
| Password hash formats/upgrades — PWD-002 | [guide/password-storage.md](guide/password-storage.md) | [tutorial/password-hash-upgrade.md](tutorial/password-hash-upgrade.md) |
| Email delivery/verification — EMAIL-001 | [guide/email-and-verification.md](guide/email-and-verification.md) | Tutorials link to this for workflow context; [assessments/functional-operational-testing.md](assessments/functional-operational-testing.md) owns observed delivery evidence |
| Rate limits/Redis — RATE-001 | [guide/authentication-protection.md](guide/authentication-protection.md) | [guide/database-configuration.md](guide/database-configuration.md) owns Redis connection setup; [tutorial/rate-limits.md](tutorial/rate-limits.md) |
| HTTP security headers — NET-001 | [guide/network-security.md](guide/network-security.md) | No dedicated tutorial or dedicated test class is mapped; confirm behavior/test owner before claiming verified defaults |
| CORS — CORS-001 | [guide/network-security.md](guide/network-security.md) | [tutorial/browser-cookie-authentication.md](tutorial/browser-cookie-authentication.md) demonstrates browser use; no separate CORS workflow is needed unless a distinct scenario is approved |
| Reverse proxy/forwarded-header trust — PROXY-001 | [guide/network-security.md](guide/network-security.md) | [tutorial/reverse-proxy.md](tutorial/reverse-proxy.md); deployment network controls remain operator-owned |
| TLS/inbound mTLS — TLS-001 | [guide/network-security.md](guide/network-security.md) | [tutorial/tls-https.md](tutorial/tls-https.md), [tutorial/inbound-mtls.md](tutorial/inbound-mtls.md); test certificates do not establish deployment lifecycle |
| Request IDs — REQID-001 | [guide/api-usage.md](guide/api-usage.md) is the current API-level reference | [guide/network-security.md](guide/network-security.md) currently has only a partial pointer; dedicated topic location/tutorial ownership is unresolved |
| Bootstrap admin/recovery controls — ADMIN-001 | [guide/initial-admin.md](guide/initial-admin.md) for bootstrap settings; [guide/api-usage.md](guide/api-usage.md) for admin endpoints | [tutorial/initial-admin.md](tutorial/initial-admin.md); recovery/session evidence in assessment |
| Persistence/migrations — DB-001 | [guide/database-configuration.md](guide/database-configuration.md) for connection; [guide/database-migrations-and-seeding.md](guide/database-migrations-and-seeding.md) for schema changes | [database-logical-model.md](database-logical-model.md) owns logical model; connection/migration tutorials are workflows |
| Backup/restore/storage — BACKUP-001 | **No canonical operations guide currently exists.** [guide/getting-started.md](guide/getting-started.md) has brief setup references only. | [tutorial/database-backups.md](tutorial/database-backups.md) is a short setup/run workflow; operational test evidence belongs to assessment. A guide proposal requires approval (see [restructure plan](DOCUMENTATION-RESTRUCTURE-PLAN.md)). |
| Welcome/root response — API-001 | [guide/api-usage.md](guide/api-usage.md) | [guide/troubleshooting.md](guide/troubleshooting.md) links the observed endpoint; no dedicated tutorial is warranted absent a use case |
| API errors/validation — API-002 | [guide/api-usage.md](guide/api-usage.md) for response contract | [guide/troubleshooting.md](guide/troubleshooting.md) owns diagnosed recovery procedures; test/evidence links stay in catalog/assessments |
| Suspicious authentication/step-up — RISK-001 | [guide/authentication-protection.md](guide/authentication-protection.md) | [tutorial/suspicious-authentication.md](tutorial/suspicious-authentication.md); security assessment owns formal requirement dispositions |

## Confirmed overlaps and pointer policy

These are intentional adjacent pages, not proven duplicate documents. Until
approval and content-diff review, preserve all paths and remove neither content
nor compatibility routes:

- Guide/tutorial pairs repeat prerequisites and short explanations so a
  workflow is self-contained. Keep normative behavior in the guide; keep steps,
  observations and cleanup in the tutorial.
- `guide/api-usage.md` and the feature-specific guides both name routes.
  Keep the endpoint inventory, methods and common contract in API Usage; keep
  only feature-specific security rules in the focused guide and link back.
- `guide/tenancy-and-roles.md` explains the model while
  `guide/shared-tenant-onboarding.md` explains setup; they are reference vs
  operation, not interchangeable.
- `guide/external-idp-integration.md` and API Usage overlap on External IdP
  routes; retain detailed routes/requests in API Usage and provider trust,
  identity semantics, and recovery policy in the integration guide.
- `guide/jwt-and-sessions.md` and `guide/jwt-integration.md` separate issuer
  operation from downstream validation. Keep that distinction explicit.
- Network, TLS, proxy and browser-cookie pages share settings. Keep the network
  guide canonical and browser tutorials executable; avoid duplicating
  certificate/proxy security policy in each tutorial.
- Getting Started links to backup details while the backup tutorial is the
  only workflow. Do not treat either as a complete restore/DR reference.
- `features/README.md` is an intentional compatibility pointer. Continue to
  preserve it and route updates to `FEATURE-CATALOG.md`.
- Security scope, matrix, evidence ledger, repository inventory and
  authentication/session review each have different formal roles. Historical
  baseline/review records must remain available and must not be collapsed into
  the catalog or operational assessment.

## Limits

The ownership assignments use current page purpose and existing links; they
are not approval to relocate documents or change user-facing URL structure.
Where a single topic has two canonical pages, the split is named explicitly
above. Ownership changes involving the security assessment, migration safety,
tenant isolation, backup/recovery, or external identity require review by the
relevant engineering, operations, or assessment owner.
