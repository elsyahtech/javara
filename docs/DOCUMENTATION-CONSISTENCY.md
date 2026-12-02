# JAVARA Documentation Consistency Assessment

## Scope and method

This is the Phase 3 source-to-documentation reconciliation for the full
`docs/` tree. It compares documentation with the shipped Spring defaults,
configuration-property declarations, controller mappings/security annotations,
tenancy and identity configuration, Flyway migrations, relevant test locations,
scripts, and existing assessment records. The review was a static checkout
inspection; it did not run the application, execute tutorials, contact
providers, or re-perform historical tests. Statements below distinguish
observed source facts from documentation/evidence limitations. No ASVS status
or production-readiness conclusion is inferred.

**Scope boundary:** this is a bounded documentation consistency review, not an
exhaustive API-contract audit. Endpoint review compared selected controller
routes/methods and security annotations. It did not enumerate and verify every
request/response DTO, status code, authorization expression, generated API
schema, or every route-specific failure case.

## Consistency findings

| Area | Source cross-check | Documentation result and remaining limit |
|---|---|---|
| Configuration and defaults | Compared `src/main/resources/application.yml`, property binding prefixes, and the guide examples. Confirmed packaged defaults include `app.tenancy.mode=SINGLE`, auth/resource-server/rate-limit switches enabled, app timezone `UTC`, TLS disabled, and server client-auth `none`. Bound prefixes include `app.features`, `app.tenancy`, `app.security.jwt`, `.mfa`, `.external-idp`, `.session`, `.service-auth`, `.password-policy`, `.bootstrap-admin`, `.suspicious-authentication`, `app.middleware.rate-limit.*`, `app.email`, `app.web.cors`, and `app.web.request-id`. | Focused guides use these names; `authentication-protection.md` uses the actual `app.middleware.rate-limit.*` prefix. Local generated `config/application.yml` is environment-specific and must not be substituted for packaged defaults. Defaults differ by setup path/profile, so statements such as “default” must keep their scope explicit. Full profile/environment-variable precedence was not exhaustively validated. |
| Endpoints and methods | Read controller `@RequestMapping` and HTTP method mappings for auth, sessions, users, roles/audits, tenant and external invitations, external identity, service clients, JWKS and welcome routes. Examples match observed methods/paths, including `GET /`, `GET /.well-known/jwks.json`, `POST /api/v1/auth/*`, `POST /api/v1/external/invitations/{,recovery,accept}`, and the tenant/user administration routes. | API Usage and linked guides are the endpoint references. This is a route/method cross-check, not an exhaustive audit of every DTO, status code, authorization expression, or generated API schema. Further targeted method/DTO review remains necessary for new or changed routes. |
| Authentication and authorization | Compared route annotations, `@PreAuthorize` usage, security configuration, and tenant filter behavior to the user-facing guides. The docs separate user Bearer/cookie authentication, service-client credentials, external IdP Bearer tokens, local roles/permissions, tenant membership and platform-admin controls. | Stated boundary is consistent at the reviewed examples: a tenant key selects context but does not confer access; acceptance-token exceptions are documented; `GLOBAL` identity changes in SHARED need platform authority. The documentation and tests do not establish exhaustive authorization/isolation assurance. |
| SINGLE / SHARED | Checked `TenancyMode`, `TenancyConfiguration`, packaged defaults, tenant filter/resolver and setup flows. `SINGLE` is default; `SHARED` is implemented. Shared mode requires a resource server plus auth API or identity management; service-client auth is not tenant-scoped and is disabled/rejected in SHARED. | Guides correctly explain both modes, separate tenant context from permission, and state limits. A wider tenant-isolation review and deployment-level checks are still required; no broad isolation pass is claimed. |
| External IdP and MFA | Compared the external JWT decoder/configuration, identity links, provisioning/invitation/recovery controllers/services, MFA properties, profiles, and auth routes. External tokens require the configured issuer/audience/signature path and explicit identity mapping; local MFA applies to built-in auth, not IdP MFA. `IDP-002` has distinct invitation and recovery operations. | External IdP and MFA guides reflect the separation. `tutorial/external-idp.md` demonstrates single-mode bootstrap but not the invitation/recovery workflow; the full WebAuthn tutorial is not recorded as browser E2E. Automated evidence with fixtures/mocks is distinct from live provider proof. |
| Errors and troubleshooting | Compared common error contract references with `ApiExceptionHandler` and reviewed the symptom index in `guide/troubleshooting.md` and its linked setup, invitation, tenant-header and SHARED/service-auth playbooks in `docs/troubleshoot/`. | The index routes readers to focused playbooks that state remediation and avoid destructive database recovery. The API guide owns common status/response semantics; troubleshooting playbooks own incident-like recovery procedures. This is not a complete error-code catalogue. Avoid treating historical error descriptions as universal current behavior without rechecking source. |
| Database, migrations and deployment | Counted 16 versioned migrations (`V1`–`V16`), reviewed datasource/Flyway guidance and deployment scripts. Confirmed TLS is opt-in in packaged defaults; backup/restore scripts are separate from Flyway migrations. | Two example-migration instructions used `V14`, which is not the next version after current `V16`; corrected to `V17` with an instruction to re-check the live migration directory. Backup tutorial exists, but no canonical backup/restore operations guide exists. Restore and S3-compatible local evidence is not AWS S3 or production DR evidence. Upgrade/rollback and production migration drills are not documented as completed. |
| Catalog and evidence | Parsed the feature index and distinct mapping sections in `FEATURE-CATALOG.md`; verified **31 distinct IDs** and separate implementation, normalized mapping, and configuration tables. Linked tests/evidence were treated as locations/records rather than proof of current execution. | Catalog structure and count agree with the source inventory claim; its explicit gaps remain relevant. It should be updated when source paths, config, docs, or test evidence change. Historical evidence remains bounded by its recorded provenance and environment. |
| Internal navigation | An initial manual check found 582 relative links and 22 unresolved assessment-row fragments; explicit stable row anchors were added for AUTH-01..11 and SES-01..10. The earlier final count of 820 had no retained command or parser and is not reproducible. The first scripted run counted 821 before these auditor-driven documentation refinements. | Reproducible check: [`validate_doc_links.py`](../tools/validate_doc_links.py) version 1.2.0, run with `python3 tools/validate_doc_links.py` on Python 3.13.2 using only the standard library. It scans Markdown under `docs/`, ignores fenced/inline code and external URLs, and supports inline link/image targets, query/fragment and URL-encoded paths, directory targets, case-insensitive URI schemes, ATX and single-line Setext headings (including duplicate slugs), and HTML `id`/`name` anchors. The latest run on 2026-12-02 scanned **84 Markdown files and 946 relative links, with 0 unresolved targets/fragments**. Focused regression cases are in [`test_validate_doc_links.py`](../tools/tests/test_validate_doc_links.py) and run with `python3 -m unittest discover -s tools/tests -v`. This is not a full CommonMark parser: reference-style links, raw HTML `href`, nested-parenthesis destinations, and multiline Setext headings are unsupported; a source search found no reference-style or raw HTML `href` links in the reviewed docs. |

## Confirmed corrections made during this audit

1. `guide/database-migrations-and-seeding.md` and
   `tutorial/database-migrations.md` now use `V17__create_products.sql` for
   the example, matching current `V16` while telling readers to select the
   next version if the migration set changes.
2. `security/assessment/authentication-session-review.md` now publishes
   explicit AUTH/SES row anchors used by `security/asvs-matrix.md`.
3. `EVIDENCE-STANDARD.md` now includes the repeatable link-check command and
   keeps source/test cross-checks in the manual documentation quality gate.
   The helper is not currently wired into CI.

These are documentation-only corrections plus a local documentation
validation helper and its focused tests. No application source/tests,
configuration, migrations, or runtime/operational scripts were changed.

## Remaining discrepancies and blockers

| Priority | Discrepancy / gap | Required disposition |
|---|---|---|
| P0 — resolved | Migration tutorial/guide pointed at V14 although current application migrations end at V16, risking an out-of-order local Flyway migration. | Corrected to V17; confirm current maximum before each use. |
| P0 — resolved | ASVS matrix linked to AUTH/SES table-row fragments with no matching anchors. | Explicit stable anchors added; final link check required. |
| P1 | Backup/restore has an executable tutorial and evidence, but no canonical operator guide covering restore selection, validation, retention/cleanup, and production recovery boundaries. | Owner/approver needed before adding a guide; do not promote local test evidence to production DR assurance. |
| P1 | `IDP-002` invitation/recovery is described in the guide/API reference, but no focused tutorial exercises its complete administrator + external user path. | External IdP and tenant workflow owners must approve safe test prerequisites and recovery scenario. |
| P1 | WebAuthn/passkey material has a tutorial and unit/schema tests, but no retained full browser/authenticator E2E result. | Keep “tutorial exists” distinct from “tutorial verified”; run only in a controlled environment and record the boundary. |
| P1 | Feature-level authorization and SHARED isolation, live IdP/SMTP interoperability, production proxy/TLS, migration rollback, and real-provider backup/DR remain unproven or only partially assessed. | Engineering/operations/assessor approvals and environment-specific evidence are prerequisites; these are not documentation-only claims to resolve. |
| P1 | The security assessment contains explicit historical baselines and an evolving review that predate some current changes. | Preserve as historical evidence; an assessor must review before changing any formal disposition or calling an old record current. |
| P2 | `NET-001`, `REQID-001`, and `BACKUP-001` lack a complete, dedicated tutorial/guide/test story; several routes have only broad or source-level references. | Improve ownership and scenario-level mapping incrementally; first approve the scope and canonical owner in the restructure plan. |
| P2 — partly addressed | No CI-enforced documentation quality gate exists. A reproducible local Markdown link/anchor helper is now available, but it does not validate source claims or API contracts. | Run the helper locally; CI integration and broader API-contract checks remain separate approved work. |

The details of document state and feature crosswalk are in
[DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md) and
[DOCUMENTATION-GAP-ANALYSIS.md](DOCUMENTATION-GAP-ANALYSIS.md). This assessment
does not convert any unresolved item to a pass. `git diff --check` passed for
tracked changes; new-file whitespace is also checked in the final change
verification. No application test suite or tutorial was run for this
documentation-only change.
