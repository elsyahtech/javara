# SINGLE-mode manual permission matrix

## Purpose and scope

Use this checklist to manually verify role and permission boundaries for
`SINGLE` tenancy, including role assignment, role administration, audit access,
and pagination. It is an execution worksheet: record actual status codes,
sanitized results, build identity, and evidence IDs; do not mark a check passed
before running it.

This is not a tenant-mode matrix and does not cover every business workflow
behind every permission. It verifies representative protected operations for
each permission exposed by the current role-permission model.

## Important authorization distinctions

- `USER` always has `auth:self`. Replacing a user's role assignments always
  keeps or restores the `USER` role.
- `ADMIN` is a role with application permissions, including `roles:assign`.
  Platform role administration is a separate platform-administrator
  designation; do not assume that assigning the `ADMIN` role alone grants
  `platform:roles:manage`.
- `roles:assign` permits user-role assignment and tenant role-audit reads. It
  does not grant role-definition CRUD.
- Migration V18 adds `mfa-recovery:manage` to the assignable permission
  catalog and grants it to the built-in `ADMIN` role. Custom roles must be
  given this permission explicitly.
- `platform:roles:manage` is not an assignable permission in the role
  permission catalog. It is granted to platform administrators separately.
- Authorities from multiple assigned roles are additive. A custom test
  account should have `USER` plus only the one permission being tested.
- Requests which rely on a user's own identity can succeed without an
  administrative permission. For denial checks, use a different disposable
  target account, not the caller's own ID.

## Prepare a safe test environment

Run against a disposable local/test `SINGLE` environment, never production.

1. Prepare:
   - a platform administrator account (`P-ADMIN`);
   - a standard account with only `USER` (`P-USER`);
   - one disposable target user with an active session (`P-TARGET`);
   - a disposable custom role and account (`P-CHECK`) for permission-specific
     allow tests. Keep `USER` assigned and add only the permission under test.
2. Record the base URL, tenancy mode, application/JAR version or source
   revision, database/profile, test date/time and operator in the evidence
   record. Do not retain passwords, tokens, emails, or raw personal data.
3. Use a fresh login for each principal. Confirm role assignments via
   `GET /api/v1/users/{userId}/roles` and platform-admin status via the
   administrator setup/source of truth; role name `ADMIN` alone is not proof
   of platform-admin status.
4. For mutating checks, capture the target state before and after. Clean up
   disposable users, sessions, and custom roles only after capturing the
   expected audit/readback evidence. A role assigned to a user cannot be
   deleted until it is unassigned.

Use:

```text
Authorization: Bearer <access-token-for-principal-under-test>
```

Expected results below assume valid request bodies, existing test targets,
enabled feature modules, and a fresh rate-limit window. `401` means missing or
invalid authentication; `403` means authenticated but not authorized. A
validation/business-rule response (for example `400`, `404`, or `409`) is not
proof of an authorization denial; make the request otherwise valid.

## Permission operation matrix

For each assignable permission, verify the protected operation once as
`P-CHECK` (allow), then repeat it as `P-USER` (deny). Verify that a denied
mutation leaves target state unchanged. `P-ADMIN` is a control for intended
administrator access, but does not replace the per-permission custom-role
check.

| Permission / authority | Representative operation | Expected allow | Expected deny | Actual allow / deny | State unchanged after denial? | Evidence ID / notes | Status | Remarks |
|---|---|---:|---:|---|---|---|---|---|
| `auth:self` (baseline `USER`) | `GET /api/v1/auth/mfa` for the caller | `P-USER`: `200` | Unauthenticated: `401` | `P-USER`: `httpCode=200`; unauthenticated: `httpCode=401` | N/A |  | Passed | Both observed status codes match expectations. Run started 2026-12-07 17:38:39.764 +07:00. |
| `users:read` | `GET /api/v1/users?page=0&size=1` | `P-CHECK`: `200` | `P-USER`: `403` | `P-CHECK`: `httpCode=200`; `P-USER`: `httpCode=403` | N/A |  | Passed | Both observed status codes match expectations; individual test time not recorded. |
| `users:manage` | `POST /api/v1/users` with a valid disposable test-user request | `P-CHECK`: `201` | `P-USER`: `403` | `P-CHECK`: `httpCode=201` with permission granted, then `httpCode=403` after permission revocation; `P-USER`: `httpCode=403` | Confirmed unchanged after denied request |  | Passed | Dynamic permission grant/revocation behaved as expected; user reports denied attempts did not change state. |
| `roles:assign` | `PUT /api/v1/users/{targetUserId}/roles` with a valid assignment | User with `roles:assign`: `200` | User without `roles:assign`: `403` | Test user: `httpCode=200` after `roles:assign` was added to `TEST_USER_PLUS_MANAGE`; after ADMIN removed that role, valid PUT body `{"roles":["USER"]}` returned `httpCode=403` | Confirmed unchanged: ADMIN GET before and after denied PUT both returned `httpCode=200`, `data=["USER"]` | `USER` remains assigned | Passed | Grant/revoke behavior and no state change after the denied PUT are confirmed. The test user's GET of another user's roles was denied, so the state comparison was correctly made as ADMIN. |
| `service-clients:manage` | `GET /api/v1/service-clients?page=0&size=1` | `P-CHECK`: `200` | `P-USER`: `403` | `P-CHECK`: `httpCode=200`, `Service clients retrieved successfully`; after ADMIN removed the temporary role and assignment readback returned `["USER"]` (`200`), the test user got `httpCode=403`, `Access is denied`. | N/A | Requires service authentication feature | Passed | ADMIN preflight `200`; temporary role creation `201`, assignment `200`, permission-holder access `200`, and access denial after role removal `403`. |
| `sessions:manage` | `POST /api/v1/admin/users/{targetUserId}/sessions/terminate` with the actor's current password | `P-CHECK`: `200` | `P-USER`: `403` | P-TARGET initially had 1 active session. ADMIN assigned `TEST_SESSIONS_MANAGE_20261207` to P-CHECK (`200`; roles `["TEST_SESSIONS_MANAGE_20261207","USER"]`). P-CHECK termination returned `httpCode=200`, `User sessions terminated successfully`; GET sessions with the old target token returned `httpCode=401`, `Authentication is required`. After a fresh target login, GET sessions returned `httpCode=200` with 1 active session. ADMIN removed the temporary role from P-CHECK (`200`; assignments `["USER"]`); its terminate request returned `httpCode=403`, `Access is denied`. Post-denial GET sessions returned `httpCode=200` with 1 active session. | Confirmed unchanged: target had 1 active session before and after denied request | P-TARGET is disposable and distinct from actor | Passed | Allowed termination, old-token rejection, denial without `sessions:manage`, and unchanged active target-session state are confirmed. |
| `password-resets:manage` | `POST /api/v1/admin/users/{targetUserId}/security/force-password-reset` with a valid request | `P-CHECK`: `202 Accepted` | `P-USER`: `403` | P-TARGET precondition: `GET /api/v1/auth/sessions` returned `httpCode=200` with 1 active session. First P-USER request returned `httpCode=429`; after the matching local Redis key was absent, a valid P-USER request returned `httpCode=403`, `Access is denied`. A temporary role with only `password-resets:manage` was created (`201`) and assigned to P-CHECK with `USER` retained (`200`); P-CHECK's valid request returned `httpCode=202`, `Emergency credential reset applied; sessions revoked and account locked. Verify notification delivery.` P-ADMIN removed the temporary assignment (`200`; P-CHECK roles `["USER"]`) and deleted the role (`200`, `Role deleted successfully`). After reset, old-password login returned `httpCode=401`, `Invalid email or password`. Support recovery was authorized; the target received the recovery email, reuse of the invalidated password was rejected, a new password reset succeeded, old-password login remained `401`, and new-password login returned `httpCode=200`, `Login successful`. | Confirmed unchanged after denial: P-TARGET had 1 active session before and after the denied request (`GET /api/v1/auth/sessions`: `httpCode=200`, `data` count 1). The allowed request then intentionally reset target security state; recovery restored access with a new password. | Destructive allow operation applied to the disposable LOCAL target. Emergency alert and recovery emails were received. Credential values and recovery link were not retained. | Passed | Expected deny/allow behavior, recovery flow, old-password rejection, new-password login, and temporary role cleanup confirmed. |
| `mfa-recovery:manage` | `POST /api/v1/admin/users/{targetUserId}/security/mfa/force-reset` with a valid request and actor's current password | `P-CHECK`: `202 Accepted` | `P-USER`: `403` | [`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091): P-CHECK had `USER` plus a custom role with only `mfa-recovery:manage` (no `ADMIN`); fresh login `200`; force-reset `202`. Target's two old sessions were revoked (`401` on old token), and reenrollment completed. [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090): standard USER `403`, wrong-password `401`, and disabled-mode `403`. | P-USER denial left target unchanged per OPS-MAN-090; P-CHECK allow intentionally reset target factors and revoked sessions. | [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090), [`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091), [`OPS-AUTO-046`](functional-operational-automated-evidence.md#ops-auto-046) | Passed | Custom-role positive allow and standard-user denial confirmed; temporary role removed after testing. |
| `mfa-recovery:manage` | `POST /api/v1/admin/users/{targetUserId}/security/mfa/recovery/authorize` with a valid request and actor's current password | `P-CHECK`: `202 Accepted` | `P-USER`: `403` | [`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091): P-CHECK had `USER` plus a custom role with only `mfa-recovery:manage` (no `ADMIN`); fresh login `200`; email-link authorization `202`, recovery email received, old target session rejected (`401`), and link confirmation/reenrollment completed (`200`). [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090): standard USER `403`, wrong-password `401`, and disabled-mode `403`. | P-USER denial left target unchanged per OPS-MAN-090; P-CHECK allow intentionally authorized recovery and revoked the target session. | [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090), [`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091), [`OPS-AUTO-046`](functional-operational-automated-evidence.md#ops-auto-046) | Passed | Custom-role positive allow and standard-user denial confirmed; temporary role removed after testing. |
| `platform:roles:manage` (platform designation, not assignable) | `GET /api/v1/roles` and `GET /api/v1/roles/permissions` | `P-ADMIN`: `200` | `P-USER`: `403` | P-ADMIN: both endpoints returned `httpCode=200` (`Roles retrieved successfully`; `Permissions retrieved successfully`). P-USER: both endpoints returned `httpCode=403`, `Access is denied`. | N/A | P-USER has only `USER`; platform designation is not assigned through a tenant role. | Passed | Both platform-role catalog endpoints matched the expected control and denial statuses. |

When checking `users:manage`, `roles:assign`, or
`password-resets:manage`, use a disposable target and valid request data.
Perform the `P-USER` denial before any allowed mutation where possible, and
compare the relevant user/role/session state before and after.

## MFA recovery authorization boundaries

The permission rows above cover allow/deny checks for both administrative
recovery operations. Use a fresh `SINGLE` test environment and disposable
accounts. Keep `USER` assigned to `P-CHECK` and add only
`mfa-recovery:manage`. For each denied request, use valid request data and a
different target from the actor; record target factor, session, and recovery
state before and after. The expected responses below describe current
implementation behavior, not test results.

| Check | Setup and request | Expected result | Target state after rejection | Actual result / evidence | Status |
|---|---|---:|---|---|---|
| Denial does not change target | Run each endpoint in the permission rows as `P-USER` without `mfa-recovery:manage`, using a valid body and a separate active target | `403` | Factors and active sessions unchanged; no recovery is created | [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090): both endpoints returned `403`; after denials, MFA status was `200` with Email OTP still enrolled, `mfa_recovery_required=false`, and active sessions remained 1. [`OPS-AUTO-046`](functional-operational-automated-evidence.md#ops-auto-046) additionally verifies no recovery token or audit mutation. | Tested — Passed |
| Wrong administrator password | Run each endpoint as an authorized administrator with a valid token, but an incorrect `currentPassword` | `401` | Factors and active sessions unchanged; no recovery is created | [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090): both endpoints returned `401`; target factor remained enrolled and active session count remained 1. [`OPS-AUTO-046`](functional-operational-automated-evidence.md#ops-auto-046) additionally verifies recovery/audit state remains unchanged. | Tested — Passed |
| Recovery mode disabled | Set recovery mode to `DISABLED`; run each endpoint as an authorized administrator with the correct password | `403` | Factors and active sessions unchanged; no recovery is created | [`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090): both endpoints returned `403` with an ADMIN permission and correct password; post-check showed `mfa_recovery_required=false`, Email OTP factor count 1, and active session count 1. The first force-reset attempt was rate-limited (`429`, `Retry-After: 343`) and the test passed after the stated cooldown. [`OPS-AUTO-046`](functional-operational-automated-evidence.md#ops-auto-046) also covers both denial paths. | Tested — Passed |
| External IdP target | In `SINGLE`, use an active external-identity-provider target; run each endpoint as an authorized administrator with the correct password and enabled mode | `409` | Target factors, sessions, and account state unchanged | Not run | Not run |
| Inactive local target | In `SINGLE`, deactivate a local target; run each endpoint as an authorized administrator with the correct password and enabled mode | `409` | Target factors and sessions unchanged | Not run | Not run |
| Shared tenancy | In a disposable `SHARED` environment, run each endpoint as an authorized administrator with a valid target and request | `403` | Target factors and sessions unchanged; no recovery is created | Not run | Not run |

For email-link authorization, also confirm SMTP delivery and the target's
verified email before interpreting an allow or deny response. Do not mark any
of these checks passed until the request result and state readback have been
captured.

## Role assignment boundaries

Use a disposable target with a known initial assignment such as `["USER"]`.
Record the exact sanitized request and readback.

| Check | Request / setup | Expected result | Actual result | Readback / state unchanged? | Evidence ID / notes |
|---|---|---:|---|---|---|
| Authorized replacement | `P-ADMIN` calls `PUT /api/v1/users/{targetUserId}/roles` with a valid role list | `200`; response/readback includes assigned roles and baseline `USER` | `httpCode=200`; ADMIN PUT `{"roles":["USER"]}` returned `data=["USER"]` ([OPS-MAN-062](functional-operational-manual-evidence.md#ops-man-062)). The current permission run also assigned a temporary custom role while retaining `USER` (`httpCode=200`). | Readback confirmed `["USER"]` in OPS-MAN-062; current permission run readback returned `["TEST_PASSWORD_RESETS_MANAGE_20261207","USER"]`, then cleanup restored `["USER"]`. | Manual allow evidence exists; exact state replacement to a new role and final readback are recorded across OPS-MAN-062 and this run. |
| Standard-user denial | `P-USER` calls the same endpoint with `{"roles":["USER"]}` | `403`; target roles remain unchanged | `httpCode=403`, `Access is denied` ([OPS-MAN-063](functional-operational-manual-evidence.md#ops-man-063)); roles:assign denial is also recorded in the permission-operation matrix above. | ADMIN readback before/after denied request remained `["USER"]` (permission-operation matrix above). | Existing evidence; no rerun needed. |
| `USER` default retention | Authorized caller submits a valid role list that omits `USER` | `200`; readback still includes `USER` | Manual: not separately exercised. Automated integration `roleManagementEndpointsRequirePermissionAndPreserveBaselineUserRole` passed in [`OPS-AUTO-039`](functional-operational-automated-evidence.md#ops-auto-039): ADMIN PUT `{"roles":["<generated-test-role>"]}` returned `200` with `USER` and that role; service readback also retained `USER`. | Automated response and service readback confirmed `USER` retention. | Automated evidence only; do not repeat for this permission matrix unless manual-only evidence is explicitly required. |
| Duplicate role rejection | Authorized caller submits `{"roles":["USER","USER"]}` | `400`; target assignments unchanged | `httpCode=400`, `Role assignments must not contain duplicates` | Confirmed unchanged: ADMIN readback returned `httpCode=200`, `data=["USER"]` | Manual validation and unchanged-state readback confirmed. |
| Empty role list rejection | Authorized caller submits `{"roles":[]}` | `400`; target assignments unchanged | `httpCode=400`, `roles: must not be empty` | A readback after this and the subsequent unknown-role request returned `httpCode=200`, `data=["USER"]`; no separate readback immediately after the empty-list request was retained. | Request result confirmed; state readback is after both rejected requests. |
| Unknown role rejection | Authorized caller submits a syntactically valid role key that does not exist | `400` or documented not-found response; assignments unchanged | Request body `{"roles":["HAHAHAHAH"]}` returned `httpCode=400`, `One or more roles are unavailable`; `HAHAHAHAH` was absent from the role catalog. | Subsequent role readback returned `httpCode=200`, `data=["USER"]`. Endpoint path and target identifier were not retained. | Manual rejection and post-sequence state readback reported; confirm endpoint was the user-role assignment route if this must be tied specifically to that route. |

Do not use the last-role-manager check in a shared or production environment.
It is a safety boundary, not a routine mutation. The user-role assignment API
requires the caller to have `roles:assign` and separately prevents users from
removing their own role-management access. The final-manager guard to exercise
through the API protects role-definition update/deletion; in `SINGLE`, its
count is scoped to the default tenant.

## Role-definition management

These operations require the separate `platform:roles:manage` authority. Use a
uniquely named disposable role and only permissions returned by
`GET /api/v1/roles/permissions`.

| Check | Request | Expected result | Actual result | Audit/readback | Evidence ID / notes |
|---|---|---:|---|---|---|
| Read role catalog | `GET /api/v1/roles` | `P-ADMIN`: `200` | `httpCode=200`, `Roles retrieved successfully`; also returned `200` while P-ADMIN's tenant `ADMIN` assignment was temporarily removed during the isolated final-manager check. | Catalog remained accessible through platform designation; temporary test role was subsequently deleted. | Current manual run; no repeat needed. |
| Read permission catalog | `GET /api/v1/roles/permissions` | `P-ADMIN`: `200` | `httpCode=200`, `Permissions retrieved successfully` (reported in the current local run). | The full catalog payload was not retained. Permissions tracked in this matrix include `roles:assign`, `users:read`, `users:manage`, `service-clients:manage`, `sessions:manage`, `password-resets:manage`, and `mfa-recovery:manage` (added in V18; recovery allow/deny checks are recorded in OPS-MAN-090/091). | The new permission's assignability was confirmed by successful role creation/assignment in OPS-MAN-091; full catalog payload remains unretained. |
| Standard-user denial | Repeat both catalog requests as `P-USER` | `403` for each |  | No mutation |  |
| Create test role | `POST /api/v1/roles` with unique key and an allowed permission | `201` | `httpCode=201` for `TEST_SVC_CLIENTS_MANAGE_20261207`, `TEST_SESSIONS_MANAGE_20261207`, and `TEST_MFA_RECOVERY_20261208` | The recovery role contained only `mfa-recovery:manage`; assignment to P-CHECK retained `USER` (`200`). It was unassigned and deleted after the recovery checks ([`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091)). |  |
| Update test role | `PUT /api/v1/roles/{roleKey}` with same key and changed allowed permissions | `200` | Historical local test changed a disposable role from `users:manage` to `users:read` and back; exact PUT HTTP status was not retained ([OPS-MAN-073](functional-operational-manual-evidence.md#ops-man-073)). | `OPS-MAN-075` confirms `ROLE_UPDATED` audit events included before/after permission state. Exact post-update role-catalog readback was not retained. | Update behavior and audit before/after are evidenced; exact `200` status/readback remain unrecorded. The current final-manager guard rejection (`409`) is a separate case. |
| Reject key change | On an unassigned disposable custom role, send `PUT /api/v1/roles/{existingRoleKey}` with a different valid `key` in the body | `400`; stored role unchanged | Created `ROLE_KEY_CHANGE_20261207` (`httpCode=201`). PUT to `/api/v1/roles/ROLE_KEY_CHANGE_20261207` with body key `ROLE_KEY_CHANGE_MISMATCH_20261207` returned `httpCode=400`, `Role key cannot be changed`. Cleanup DELETE returned `httpCode=200`, `Role deleted successfully`. | No post-PUT catalog readback was reported before cleanup, so unchanged display/permission fields were not independently confirmed. Successful DELETE confirms the original role key remained available for cleanup. | Manual rejection and cleanup confirmed; post-PUT readback not retained. |
| Reject platform authority as role permission | On an unassigned disposable custom role, attempt to update its permissions to `["platform:roles:manage"]` while keeping the body `key` identical to the path key | `400`; role permissions remain unchanged | First attempt: role `ROLE_PLATFORM_PERMISSION_20261207` was created (`201`), but PUT returned `httpCode=400`, `Role key cannot be changed`; it was then deleted (`200`). Corrected attempt: `ROLE_PLATFORM_PERMISSION_20261207_B` was created (`201`); PUT with matching path/body key and `permissions=["platform:roles:manage"]` returned `httpCode=400`, `Unknown permissions: platform:roles:manage`; cleanup DELETE returned `httpCode=200`, `Role deleted successfully`. | No post-PUT catalog readback was reported before cleanup, so unchanged permission state was not independently confirmed. Role was unassigned throughout. | Invalid permission rejection and cleanup confirmed; direct state readback not retained. |
| Delete assigned role | Attempt DELETE while the role remains assigned | `409`; role remains |  |  |  |
| Delete unassigned test role | Unassign it from all disposable users, then DELETE | `200` | `httpCode=200`, `Role deleted successfully` for `TEST_SVC_CLIENTS_MANAGE_20261207` and `TEST_SESSIONS_MANAGE_20261207` | Both temporary roles were unassigned before deletion; post-delete catalog/audit readback not recorded |  |
| Standard-user denial | Repeat valid create/update/delete requests as `P-USER` | `403` for each | `POST /api/v1/roles` with `PUSER_CREATE_DENIAL_20261207_2120`: `403`, `Access is denied`; `PUT /api/v1/roles/PUSER_DENIAL_20261207_2120` with the same body/path key and allowed permission `users:read`: `403`, `Access is denied`; `DELETE /api/v1/roles/PUSER_DENIAL_20261207_2120`: `403`, `Access is denied`. Cleanup DELETE by `P-ADMIN`: `200`, `Role deleted successfully`. | P-ADMIN catalog readback confirmed the denied-create key was absent. The target role remained with its original display name, description, and `auth:self` permission after the denied PUT and DELETE. It was then deleted during cleanup. | Manual `SINGLE` run, 2026-12-07 21:21–21:28 +07:00. Same API process as the 17:38 run; source revision was not captured. |
| Final role-manager protection | In an isolated disposable `SINGLE` database with exactly one active role manager, a caller with `platform:roles:manage` attempts `PUT /api/v1/roles/{roleKey}` to remove `roles:assign` from that manager's sole custom role. | `409`; role definition and sole manager access remain unchanged | `PUT /api/v1/roles/TEST_LAST_ROLE_MANAGER_20261207` with permissions changed from `["roles:assign"]` to `["auth:self"]` returned `httpCode=409`, `The role change would leave a tenant without a role manager`. | Confirmed unchanged after denial: role catalog read showed the test role still has only `roles:assign`; P-ADMIN role read returned `httpCode=200`, `data=["TEST_LAST_ROLE_MANAGER_20261207","USER"]`. P-ADMIN's original `ADMIN` assignment was restored (`httpCode=200`, roles `["ADMIN","TEST_LAST_ROLE_MANAGER_20261207","USER"]`); test role was then unassigned (`httpCode=200`, roles `["ADMIN","USER"]`). | Isolated disposable SINGLE DB; preflight manager count `1`, source role `ADMIN` was system-managed. The temporary custom role was deleted after unassignment (`httpCode=200`, `Role deleted successfully`). No test role remains assigned or defined. |

Do not delete built-in roles or roles used by real users. If a deliberately
invalid request fails validation before authorization, correct the request and
repeat before recording the authorization result.

## Role audit and pagination

The tenant role-audit route is
`GET /api/v1/admin/role-audit?page={page}&size={size}`. It permits
`roles:assign` **or** `platform:roles:manage`. The separate platform role audit
route is `GET /api/v1/admin/platform/role-audit?page={page}&size={size}` and
requires `platform:roles:manage`.

Create at least one disposable role audit event (for example, create then
update the test role) so page boundaries are observable.

| Check | Principal / request | Expected result | Actual result | Metadata / event verified | Evidence ID / notes |
|---|---|---:|---|---|---|
| Tenant audit allowed by assignment authority | `P-CHECK` with `roles:assign`: `GET /api/v1/admin/role-audit?page=0&size=1` | `200` | `httpCode=200`, `Role audit events retrieved successfully` | The shared response excerpt did not include page metadata or event data; those were not recorded. The `200` confirms authorization by `P-CHECK`; page/event contents remain unverified. | Manual `SINGLE` run, 2026-12-07. No request repeat needed for the authorization result. |
| Tenant audit denied | `P-USER`: same request | `403` | `httpCode=403`, `Access is denied` ([OPS-MAN-026](functional-operational-manual-evidence.md#ops-man-026)) | No audit data returned | Existing local evidence; no rerun needed |
| Tenant audit allowed by platform designation | `P-ADMIN`: same request | `200` | `page=1&size=1`: `httpCode=200`, empty `data`, `totalElements=1`, `totalPages=1` ([OPS-MAN-011](functional-operational-manual-evidence.md#ops-man-011)); `page=0&size=1`: `httpCode=200`, one event, `totalElements=1`, `totalPages=1` ([OPS-MAN-012](functional-operational-manual-evidence.md#ops-man-012)) | Page 0 returned the initialization audit event; page 1 was correctly out of range | Existing local evidence is older and unpinned |
| Platform audit allowed | `P-ADMIN`: `GET /api/v1/admin/platform/role-audit?page=0&size=1` | `200` | Succeeded; response included role create/update/delete events and before/after state ([OPS-MAN-075](functional-operational-manual-evidence.md#ops-man-075)); exact status and pagination metadata were not retained | Role permission updates were present with before/after state | Existing local evidence; pagination not established |
| Platform audit denied | `P-USER`: same request | `403` | `httpCode=403`, `Access is denied` ([OPS-MAN-075](functional-operational-manual-evidence.md#ops-man-075)) | No audit data returned | Existing local evidence; no rerun needed |
| Valid page | Authorized principal, `page=0&size=1` | `200`; page `0`, size `1`, correct count/totals and event | `httpCode=200`; one event, `totalElements=1`, `totalPages=1`, `hasNext=false`, `hasPrevious=false` ([OPS-MAN-012](functional-operational-manual-evidence.md#ops-man-012)) | Initialization event returned | Tenant audit route; existing local evidence is older and unpinned |
| Out-of-range page | Once at least one event exists, request `page=totalPages&size=1` | `200`; empty event list, page metadata retained | `page=1&size=1`: `httpCode=200`, empty `data`, `totalElements=1`, `totalPages=1` ([OPS-MAN-011](functional-operational-manual-evidence.md#ops-man-011)) | Zero-based page 1 was out of range when `totalPages=1` | Tenant audit route; existing local evidence is older and unpinned |
| Negative page | Authorized principal, `page=-1&size=1` | `400` | `P-CHECK` request to `GET /api/v1/admin/role-audit?page=-1&size=1`: `httpCode=400`, `Page must be zero or greater` | Standard error envelope returned with the expected validation error | Manual `SINGLE` run, 2026-12-07; P-CHECK's valid-page request returned `200`. |
| Oversized page | Authorized principal, `page=0&size=101` | `400` | `P-CHECK` request to `GET /api/v1/admin/role-audit?page=0&size=101`: `httpCode=400`, `Page size must be between 1 and 100` | Standard error envelope returned with the expected validation error | Manual `SINGLE` run, 2026-12-07; P-CHECK's valid-page request returned `200`. |

The API uses zero-based page indexes. An out-of-range page is an empty
successful page, not `404`. Do not infer platform-audit pagination from a
tenant-audit pagination result; test both routes if both are in scope.

## Completion record

Record one row per check, including failures and blocked checks. Use the
project's [evidence standard](../EVIDENCE-STANDARD.md) for run provenance.
The source/build identifiers below apply to every permission check performed
against that same build. Start a new row if the tested source or JAR changes.
For a dirty worktree, record a source/build-input fingerprint instead of
treating the base commit as an exact source identifier. Enter `N/A` when a
packaged JAR was not used.

| Run date/time and timezone | Operator | Source commit SHA or dirty source/build-input fingerprint | JAR SHA-256 | Application/runtime and environment/profile | Tenancy | Passed / failed / blocked checks | Evidence IDs |
|---|---|---|---|---|---|---|---|
| 2026-12-07 17:38:39.764 +07:00 (started) | User (name not recorded) | `not recorded` (JAR hash does not identify its source revision) | `75de84a85b66bb23b86b2de64947053389ea6a9f0ee41a5957eb1222eefd9e64` | Executable JAR; macOS 15.8.3; Temurin JDK 25.0.5+8; Spring profile `local`; PostgreSQL 16.16; Redis 7-alpine; Docker Engine 29.7.2; Compose 5.4.0. User confirms same local environment as `OPS-MAN-006`; non-secret Spring profile configuration confirmed. | `SINGLE` | `auth:self`, `users:read`, `users:manage`, `roles:assign`, `service-clients:manage`, `sessions:manage`, `password-resets:manage`, `platform:roles:manage`, tenant audit allow/deny and valid/out-of-range pagination: passed | `OPS-MAN-011`, `OPS-MAN-012`, `OPS-MAN-026`, `OPS-MAN-075`; this permission matrix |
| 2026-12-07 21:21–21:28 +07:00 | Elmansyah | `a11faf7c03e6ce9251fcbc59aa495c0dc37acace` | `75de84a85b66bb23b86b2de64947053389ea6a9f0ee41a5957eb1222eefd9e64` (same API process as 17:38 run) | Same API process/runtime as 17:38 run: executable JAR; macOS 15.8.3; Temurin JDK 25.0.5+8 (confirmed with `java -version` at 21:31); Spring profile `local`; PostgreSQL 16.16; Redis 7-alpine; Docker/Compose versions as recorded in prior run. Service versions not independently rechecked at 21:21. | `SINGLE` | Role-definition standard-user create/update/delete denial: passed; state readbacks unchanged; disposable role cleanup: passed | This permission matrix |
| 2026-12-08 (exact time not separately recorded) | User | `4accb57d6e72666d5efefcc9613a1b2038b650d6` (source matched to the running JAR by exact SHA-256 reproduction) | `06036d3eda4e67497baa22a728378d747ed39a5b96022ea25885986aa40439a4` | Same local application process; macOS 15.8.3; Temurin Java 25.0.5; `config/security.yml` fingerprint `64856ef0897dd08e625b8b00f516565839c36241034ba1b499de311cacfd9fcd`; PostgreSQL/Redis service versions not recaptured | `SINGLE` | `mfa-recovery:manage` custom-role allow on force-reset and email-link authorization: passed; both target sessions revoked and both targets re-enrolled; standard USER denials reused from OPS-MAN-090; role unassigned/deleted | `OPS-MAN-090`, `OPS-MAN-091` |

Only mark the manual column **Tested — Passed** after all required checks for
the agreed scope have been exercised and their results recorded. Keep deployment
verification separate. Remove or anonymize test data after evidence capture.
Custom-role positive authorization for both `mfa-recovery:manage` endpoints is
recorded in [`OPS-MAN-091`](functional-operational-manual-evidence.md#ops-man-091);
standard-user denial, wrong-password, and disabled-mode checks are recorded in
[`OPS-MAN-090`](functional-operational-manual-evidence.md#ops-man-090). The
remaining unrun recovery boundary checks are external-IdP targets, inactive
local targets, and shared-tenancy HTTP behavior.