# Tenancy and roles

## Organization mode and roles

`make setup` and `make install` ask whether this deployment serves one
organization or multiple organizations:

```yaml
app:
  tenancy:
    mode: SINGLE
```

`SINGLE` is the default and stores an internal default organization.
`SHARED` requires `resource-server` and either `auth-api` or
`identity-management`. External IdP deployments use `identity-management`
with `auth-api` disabled. In either mode, set
`app.security.service-auth.enabled=false`: service-client credentials are
global and are rejected in shared mode. `X-Tenant-Key` selects an active
tenant; it is not proof of membership or authorization. User authorities and
user-data queries are resolved within that tenant.

### Async tasks and tenant context

Tenant context exists only on the HTTP request thread. JAVARA does not copy it
to servlet async dispatches, `@Async` methods, executor tasks, event listeners,
or background jobs. In shared mode, tenant-scoped operations fail when the
context is missing.

If async work needs a tenant, include the tenant ID in the task or event data
and use that ID in the work. Do not expect `X-Tenant-Key` or
`TenantContextHolder` to be available after the request ends. If a task fails
because its tenant is missing, pass the tenant ID explicitly; do not fall back
to another tenant.

With built-in auth and SMTP enabled, `make tenant-setup` interactively creates
a tenant, asks for its identity model (`GLOBAL` by default) and registration
policy (`ADMIN_INVITE` by default), then emails an invitation to the initial
`TENANT_ADMIN`. With external IdP mode and SMTP enabled, the same command
requires an `INVITATION`-mode provider, asks which configured provider to use,
and creates an external invitation. External recipients accept with a signed
provider access token; no local password is created. See the
[shared-mode onboarding guide](shared-tenant-onboarding.md) for both flows.

The `app.features.*` switches in `make setup` apply to the whole installation.
JAVARA does not currently provide per-tenant feature toggles; a tenant-level
switch must not be simulated with tenant data or role assignments.

The selected mode is recorded in PostgreSQL on first startup. Changing the
configuration later without a migration causes startup to fail with a
diagnostic message.

When `auth-api` is enabled, role catalog endpoints require the
`platform:roles:manage` authority, assigned to the bootstrap platform
administrator. Tenant role assignment requires `roles:assign`:

| Method and path | Purpose |
|---|---|
| `GET /api/v1/roles` | List built-in and custom roles |
| `GET /api/v1/roles/permissions` | List permission keys that can be assigned |
| `POST /api/v1/roles` | Create a custom role |
| `PUT /api/v1/roles/{key}` | Update a custom role's name, description, and permissions |
| `DELETE /api/v1/roles/{key}` | Delete an unassigned custom role |
| `GET /api/v1/users/{id}/roles` | Read a user's roles |
| `PUT /api/v1/users/{id}/roles` | Replace a user's role assignments |
| `GET /api/v1/admin/role-audit` | Read paginated role and assignment audit events |

Built-in `USER` and `ADMIN` roles cannot be changed or deleted. A user always
retains the baseline `USER` assignment. Custom roles can use only permission
keys returned by the permissions endpoint; adding new endpoint capabilities
requires a reviewed application and database change.

Custom-role deletion is configurable with `app.security.roles.deletion-mode`:
`SOFT` is the application default and marks an unassigned role inactive while
retaining its definition, including `deleted_at` and the optional `deleted_by`
user ID; `HARD` physically removes the unassigned role and its role-permission
details. Both modes reject roles that still have user
assignments. The default can be changed interactively with
`make security-setup`, or directly in `config/security.yml`; restart JAVARA
after changing it. Deployments that omit this setting, including upgrades,
use `SOFT`; select `HARD` explicitly to retain the previous physical-delete
behavior. The soft-deleted role is hidden from the active catalog, and its
unique role key remains reserved. Built-in roles remain protected in both
modes.
This is a deployment-wide policy, not a per-request or per-tenant option.
Changing the mode affects subsequent deletions; selecting `HARD` does not
automatically purge roles already soft-deleted.

The deletion audit event records `active: false`, `deletedAt`, and `deletedBy`
as its after-state in `SOFT` mode and a null after-state in `HARD` mode. The
`deleted_by` foreign key is cleared if its user record is physically removed.
This preserves a clear distinction between deactivation and physical removal
while successful DELETE requests return HTTP `200` with the standard
`ApiResponse` success envelope and `data: null`.

### Verification notes

Local SOFT- and HARD-delete API, catalog, database, and audit checks passed on
the rebuilt JAR; see [`OPS-MAN-069`](../assessments/functional-operational-manual-evidence.md#ops-man-069)
and [`OPS-MAN-070`](../assessments/functional-operational-manual-evidence.md#ops-man-070).

User responses include the current `roles` list. The legacy singular `role`
field remains as a `USER`/`ADMIN` compatibility summary; use `roles` for current
assignments. The list shows assigned role keys, not effective permissions, and
remains available for an account whose `isActive` flag is false even though
that account receives no effective authorities. Role-assignment reads and
replacements require a non-deleted user with an active tenant membership;
otherwise they return `404`. The successful user-deletion response omits role
assignments. An authorized administrator may stage assignments while the
account is inactive; those assignments become effective only after
reactivation. Disabling an account revokes its existing sessions, and
reactivation does not restore them, so the user must authenticate again. A
legacy role can remain listed even when its platform-only permission is
ignored. Platform access is checked using server-side authorities; do not
treat a role name as proof of platform access.

The JWT `roles` claim is not used for authorization. PostgreSQL remains the
source of truth for role assignments and permissions. On each authorization
lookup, JAVARA reads the active organization's and user's authorization
revisions from PostgreSQL, then checks Redis for the matching cached role and
permission snapshot. A cache miss loads the snapshot from PostgreSQL and
caches it for up to five minutes. Role-definition permission changes advance
the organization revision; assignment and account-status changes advance the
user-membership revision in the same database transaction. Therefore the next
request after a successful change uses a new cache key and cannot receive the
old snapshot, including on another application instance. Old cache entries
expire after five minutes.

Redis is only a cache for authorization data. If a Redis cache read or write
fails, JAVARA uses PostgreSQL; if PostgreSQL cannot provide the authoritative
revision or role data, the request does not gain access from an old JWT claim.
This cache fallback is separate from authentication rate limiting, which has
its own Redis availability policy.

At runtime, change role definitions and assignments through the authenticated
role-management API so the authorization revision advances in the same
transaction. Direct SQL edits to an assigned role's permissions, assignments,
or membership while the application is running are unsupported because they
can bypass revision advancement. Use the API for operational changes. A
deployment migration that changes permissions granted to active roles must
advance `javara_tenants.authorization_revision` in the same migration
transaction; run migrations as a controlled deployment operation.

With `auth-api` disabled and `resource-server` enabled, JAVARA does not handle
user login or MFA. If external IdP mode is enabled, it validates configured
external JWTs and resolves the linked JAVARA identity, membership, and
authorities. Otherwise it accepts only JAVARA-compatible tokens.
`@PreAuthorize` authorizes the authenticated principal and authorities
provided by a validated token; it does not authenticate a user by itself.
If `resource-server` is disabled, the API filter chain does not validate bearer
tokens and unmatched routes are public. Method-level `@PreAuthorize` checks
remain active, so routes that require an authenticated principal may still
deny requests. Do not disable this module for protected endpoints.
