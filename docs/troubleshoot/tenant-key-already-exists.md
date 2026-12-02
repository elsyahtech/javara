# `make tenant-setup` reports `Tenant key already exists`

`make tenant-setup` creates a new tenant; it does not add members to an
existing tenant. This error means the key is already in the database, and the
failed attempt did not send an invitation. Do not rerun the command with that
key or drop the database.

To invite another administrator to the existing tenant, use an active
tenant-administrator account to call `POST /api/v1/admin/tenant/invitations`
with `X-Tenant-Key` set to the existing `tenant_key`, a Bearer access token,
and a JSON body such as:

```json
{
  "email": "<bootstrap-admin-email>",
  "roleKey": "TENANT_ADMIN"
}
```

The invited bootstrap account already exists globally, so accept the new
invitation using its current password. This adds that account to the tenant
without changing its platform-administrator status. If the access token has
been revoked, sign in again as the current tenant administrator to obtain a
new one.
