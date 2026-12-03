# JAVARA Documentation Gap Analysis

## Coverage method

This crosswalk covers **all 31 distinct feature IDs** listed in
[FEATURE-CATALOG.md](FEATURE-CATALOG.md). It checks whether each has a
relevant guide, tutorial, configuration explanation, troubleshooting path,
and operational/evidence reference. It does not certify that every page is
complete, a tutorial ran, or evidence proves production behavior. “Partial”
means a nearby/general reference exists but the stated feature path is not
dedicated or fully exercised; “none” means no relevant document was identified
in this review.

Priority: **P0** is a safety/correctness issue requiring immediate correction;
the known P0s found here have been corrected. **P1** is an important usability,
security/operations or evidence boundary requiring an owner/approval. **P2**
is a useful mapping or discoverability enhancement that can be staged. These
are documentation priorities, not code severity or assurance dispositions.

| ID | Canonical guide | Tutorial | Configuration documentation | Troubleshooting / operational documentation | Gap / priority |
|---|---|---|---|---|---|
| SETUP-001 | [Getting started](guide/getting-started.md) | [First Run](tutorial/first-run.md) | Getting Started + [configuration index](guide/configuration.md) | [Troubleshooting](guide/troubleshooting.md); `OPS-AUTO-001/002`, `OPS-MAN-001` | Installer-managed end-to-end Docker flow not separately evidenced; P2 |
| MODULE-001 | [Runtime modules](guide/runtime-modules.md) | [Module selection](tutorial/runtime-module-selection.md) | Runtime-modules guide | Troubleshooting covers SHARED/service-auth startup mismatch; `OPS-AUTO-004`, `OPS-MAN-003` | Route smoke did not use a valid token; P2 |
| APP-001 | [Application identity](guide/application-identity.md) | [Application identity](tutorial/application-identity.md) | Same canonical guide | No feature-specific troubleshooting; `OPS-AUTO-003` is broad only | Dedicated invalid-value test/evidence not mapped; P2 |
| TIME-001 | [Application identity](guide/application-identity.md) | [Application identity](tutorial/application-identity.md) | Same canonical guide (`app.time-zone`) | No feature-specific troubleshooting; broad regression only | Catalog maps no dedicated timezone tests; P2 |
| AUTH-001 | [API usage](guide/api-usage.md), [email/verification](guide/email-and-verification.md) | [First API](tutorial/first-api-workflow.md), [access and logout](tutorial/understanding-access.md), [public registration](tutorial/public-registration.md), [account lifecycle](tutorial/account-lifecycle.md) | Auth, email, MFA, JWT and protection guides | Troubleshooting; `AUTO-E005`, `OPS-MAN-001/004` | Several flows span guides; live SMTP is a separate boundary, not a missing unit test claim; P2 |
| USER-001 | [API usage](guide/api-usage.md), [runtime modules](guide/runtime-modules.md) | [Identity management](tutorial/identity-management.md) | Runtime module guide | General API troubleshooting; `OPS-MAN-003` checks only route/unauthenticated behavior | Valid-token administrative operations not covered by that manual evidence; P2 |
| RBAC-001 | [Tenancy and roles](guide/tenancy-and-roles.md) | [Understand access](tutorial/understanding-access.md), [roles and permissions](tutorial/roles-and-permissions.md) | Domain data; no feature-specific runtime property (catalog) | No dedicated authorization troubleshooting; partial `AUTO-E006`, `MAN-E009`, `OPS-MAN-002` | Complete role/permission and cross-tenant matrix not established; P1 assurance dependency |
| TEN-001 | [Tenancy and roles](guide/tenancy-and-roles.md), [shared onboarding](guide/shared-tenant-onboarding.md) | [First tenant](tutorial/first-tenant-workflow.md) | Tenancy/shared onboarding guides | Tenant setup playbooks; `AUTO-E006`, `OPS-MAN-002` | Broad isolation review and deployment evidence remain; P1 assessor/operations dependency |
| IDP-001 | [External IdP integration](guide/external-idp-integration.md) | [External IdP](tutorial/external-idp.md) | Same guide; [runtime modules](guide/runtime-modules.md) | General API guide; `AUTO-E006` uses controlled fixtures/mocks | No live IdP E2E record; P1 external-provider boundary |
| IDP-002 | [External IdP integration](guide/external-idp-integration.md), [API routes](guide/api-usage.md) | No invitation/recovery-specific tutorial | External IdP guide | No focused recovery troubleshooting; `AUTO-E006` includes selected invitation/email-failure cases | Add an approved invitation + recovery walkthrough and recovery failure guidance; P1 |
| TOKEN-001 | [JWT and sessions](guide/jwt-and-sessions.md), [child API integration](guide/jwt-integration.md) | [Child API JWT](tutorial/child-api-jwt.md) | JWT guide and setup references | No dedicated JWKS troubleshooting; `OPS-AUTO-003` broad only | Live JWKS/provider interoperability not evidenced; P1 if publishing production support claim |
| SESSION-001 | [JWT and sessions](guide/jwt-and-sessions.md) | [Understand access and logout](tutorial/understanding-access.md), [session management](tutorial/session-management.md) | Same guide | Session-specific troubleshooting absent; `AUTO-E005`, manual evidence | Browser-specific E2E remains distinct; P2 |
| COOKIE-001 | [JWT and sessions](guide/jwt-and-sessions.md), [network security](guide/network-security.md) | [Browser cookie authentication](tutorial/browser-cookie-authentication.md) | Both guides | No browser-cookie-specific troubleshooting; local auth/session evidence | Full browser/CSRF deployment E2E not recorded; P1 for browser adoption |
| MFA-001 | [MFA](guide/mfa.md) | [Email OTP](tutorial/mfa-email-otp.md) | MFA + [email delivery](guide/email-and-verification.md) | General email troubleshooting; local OTP evidence `MAN-E005` | SMTP reliability remains external-provider boundary; P2 |
| MFA-002 | [MFA](guide/mfa.md) | [WebAuthn passkeys](tutorial/webauthn-passkeys.md) | MFA guide | No authenticator-specific recovery troubleshooting; partial schema/enrollment evidence | Full browser/authenticator ceremony not evidenced; P1 before claiming end-to-end support |
| SVC-001 | [Service authentication](guide/service-authentication.md) | [Service clients](tutorial/service-clients.md) | Service-auth/runtime module guides | Startup incompatibility appears in troubleshooting; mapped integration tests | No workflow against a real downstream consumer; P2 |
| PWD-001 | [Authentication protection](guide/authentication-protection.md) | [Password policy datasets](tutorial/password-policy-datasets.md) | Same guide | No dedicated dataset troubleshooting; focused `AUTO-E004` | Sample data is not production corpus; approved corpus/deployment evidence remains external; P1 production dependency |
| PWD-002 | [Password storage](guide/password-storage.md) | [Password hash upgrade](tutorial/password-hash-upgrade.md) | Password-storage guide | No dedicated hash-upgrade troubleshooting; broad `OPS-AUTO-003` only | Separate retained upgrade-run evidence is not mapped; P2 |
| EMAIL-001 | [Email and verification](guide/email-and-verification.md) | [Account lifecycle](tutorial/account-lifecycle.md) | Same guide (`app.email`, Spring Mail) | SMTP issues partially covered in guide/troubleshooting; `MAN-E001/007`, `OPS-MAN-001/004` | External delivery/retry behavior not established; no durable outbox claim; P1 operations boundary |
| RATE-001 | [Authentication protection](guide/authentication-protection.md) | [Rate limits](tutorial/rate-limits.md) | Same guide + [database configuration](guide/database-configuration.md) for Redis | Redis unavailable behavior documented; `OPS-AUTO-004` | No distributed load/concurrency test or dated manual recovery workflow; P2 |
| NET-001 | [Network security](guide/network-security.md) | No dedicated header tutorial | Same guide | No specific header troubleshooting; catalog maps no dedicated security-header test | Add explicit test/result mapping and describe observed header set if needed; P2 |
| CORS-001 | [Network security](guide/network-security.md) | Browser-cookie tutorial covers CORS indirectly | Same guide | No CORS-specific troubleshooting/operational result | Tutorial is not a dedicated CORS test; P2 |
| PROXY-001 | [Network security](guide/network-security.md) | [Reverse proxy](tutorial/reverse-proxy.md) | Same guide + server setup | Direct-exposure test only; no external-proxy E2E | Operator network isolation is required; external deployment evidence remains; P1 |
| TLS-001 | [Network security](guide/network-security.md) | [HTTPS](tutorial/tls-https.md), [inbound mTLS](tutorial/inbound-mtls.md) | Same guide + setup commands | No lifecycle-specific troubleshooting; `OPS-AUTO-004` local handshake test | Certificate lifecycle/deployment and external proxy E2E not demonstrated; P1 operations boundary |
| ADMIN-001 | [Initial administrator](guide/initial-admin.md), [API usage](guide/api-usage.md) | [Disable bootstrap](tutorial/initial-admin.md) | Initial-admin guide | General setup troubleshooting; `OPS-MAN-001`, assessment refs | Recovery/session controls have partial integration mapping; P2 |
| DB-001 | [Database configuration](guide/database-configuration.md), [migrations/seeding](guide/database-migrations-and-seeding.md) | [Connection](tutorial/database-connection.md), [migration](tutorial/database-migrations.md) | Both database guides | Troubleshooting and `OPS-MAN-001` fresh migration evidence | Upgrade/rollback and production migration drill not recorded; P1 operations dependency |
| BACKUP-001 | No canonical backup/restore guide | [Database backups](tutorial/database-backups.md) | Tutorial + backup script settings | No backup troubleshooting page; `OPS-AUTO-005`, `OPS-MAN-005` | Add canonical restore/retention/recovery guide after approval; AWS S3 and production DR remain unverified; P1 |
| API-001 | [API usage](guide/api-usage.md) | Getting Started has a root curl check; no dedicated API tutorial | Not applicable (catalog) | Troubleshooting mentions endpoint; `OPS-MAN-003` status not retained | No dedicated tutorial needed; retain limited status provenance; P2 |
| API-002 | [API usage](guide/api-usage.md) | Not applicable as a standalone workflow | Not applicable (catalog) | [Troubleshooting](guide/troubleshooting.md) covers selected failures; broad `OPS-AUTO-003` only | A full error/status contract remains source/test-driven rather than a complete operations catalogue; P2 |
| REQID-001 | API usage reference is partial | No request-ID tutorial | Property appears in request-ID/API references; no focused configuration guide | No dedicated troubleshooting; broad regression only | Establish clearer canonical explanation and test/result mapping; P2 |
| RISK-001 | [Authentication protection](guide/authentication-protection.md) | [Suspicious authentication](tutorial/suspicious-authentication.md) | Same guide (`app.security.suspicious-authentication`) | Email/step-up troubleshooting is partial; `AUTO-E003` partial logic evidence | Complete local workflow and trusted-proxy checks remain; P1 before broad operational claim |

## Prioritized work

### P0 — corrected in this change

- Current migrations end at V16; local example commands previously used V14.
  The migration guide and tutorial now use V17 and say to re-check the current
  highest version before copying.
- Twenty-two fragments in the ASVS matrix did not resolve to AUTH/SES table
  rows. Stable anchors were added to all 21 corresponding assessment rows.

### P1 — do not imply closure without the named dependency

1. **Backup/restore documentation:** seek an operations owner and approval for
   a canonical guide covering setup vs restore, integrity validation,
   retention/cleanup, credentials, storage boundaries, and recovery limits.
   AWS/production DR remains deployment testing, not a docs-only fix.
2. **External IdP invitation and recovery:** approve a disposable-account
   tutorial covering administrator invitation, verified-claim acceptance,
   recovery after last-link revocation, and failure cases. Keep live provider
   testing explicit.
3. **Browser/MFA flows:** distinguish tutorial code from a tested browser and
   authenticator ceremony. Record exact client/browser/authenticator scope
   before claiming end-to-end behavior.
4. **Assurance dependencies:** role matrix, tenant isolation, deployment
   proxy/TLS, migration rollback, SMTP delivery, dataset provenance and
   production backup recovery need their respective engineering/operations/
   assessor owners. Documentation cannot itself close these evidence gaps.

### P2 — staged completeness

- Improve dedicated troubleshooting/reference links for NET-001,
  CORS-001, REQID-001, API-002 and API-001 without copying source contracts.
- Add test-method/scenario references for gaps already marked in the normalized
  catalog (notably timezone/security-header tests and concurrency mappings).
- Retain `features/README.md` and all existing guide/tutorial/security paths;
  improve indexes through links rather than moves.

## Evidence boundary

The existing catalog and assessments include historic automated/manual run
records, including unpinned broad regression results. This audit did not
rerun them or execute any tutorial. See
[DOCUMENTATION-CONSISTENCY.md](DOCUMENTATION-CONSISTENCY.md) for source
cross-checks and unresolved blockers. No “all tutorials pass” or
“production-ready” conclusion is supported.
