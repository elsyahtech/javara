# Troubleshooting

This page covers common setup and runtime failures for JAVARA users,
developers, and operators.

## `make tenant-setup` reports that the HikariDataSource is closed

### Symptoms

The command prints that the tenant was created and an invitation was sent,
then exits with an error similar to:

```text
HikariDataSource ... has been closed
```

### Cause and impact

This occurred when the tenant-setup command closed the Spring application
context before all startup checks had finished. The tenant and invitation
were provisioned before that shutdown error. If the success messages appeared,
treat the operation as complete; the non-zero command exit does not mean the
tenant creation was rolled back.

The current fix runs the tenancy-mode check before tenant provisioning and
closes the application context only after all startup runners have completed.
It does not require a database reset or a new migration.

### What to do

1. **Do not rerun with the same tenant key.** Check the command output for
   `Tenant '<key>' was created` and `An invitation was sent`. If both appeared,
   the tenant and invitation already exist.
2. **Check the invitation email** for the tenant administrator address used
   during setup, including spam or quarantine folders. The invitation token
   is single-use and expires after seven days.
3. **Start the API** with `make run` and leave it running. The tenant-setup
   command exits after provisioning, so its temporary application cannot
   serve the acceptance request.
4. **Accept the invitation** with `POST /api/v1/auth/invitations/accept`.
   Send a JSON body containing `token` (the value from the email) and
   `password`. For an existing account, use that account's current password;
   the invitation does not reset it. Never paste the real token into logs,
   tickets, screenshots, or shared troubleshooting messages.
5. If the success messages did not appear, or the email is missing, verify
   tenant and invitation metadata before retrying. This read-only query does
   not expose invitation tokens:

   ```sql
   SELECT tenant.tenant_key,
          invitation.email,
          invitation.created_at,
          invitation.expires_at,
          invitation.accepted_at,
          invitation.revoked_at
   FROM javara_tenants tenant
   LEFT JOIN javara_tenant_invitations invitation
       ON invitation.tenant_id = tenant.id
   WHERE tenant.tenant_key = '<tenant-key>';
   ```

   Replace `<tenant-key>` with the key entered during setup. An unaccepted,
   unrevoked invitation whose `expires_at` is in the future is still active.
   If the tenant or invitation exists, do not repeat provisioning; resolve
   email delivery or invitation status with the operator first.
6. If the same closed-datasource error occurs on the current code, capture the
   JAVARA version or commit and sanitized command output, including whether the
   tenant-created message appeared. Remove passwords, invitation tokens, and
   other credentials before sharing logs.

Do not drop application tables or Flyway history to recover from this shutdown
error. If the command failed before reporting successful provisioning, verify
database state before deciding whether another attempt is safe.

## Invitation acceptance returns `ECONNREFUSED 127.0.0.1:8080`

`make tenant-setup` provisions the tenant and sends the invitation, then shuts
down its temporary application. If you call the acceptance endpoint after
that command exits, no API is listening on port `8080`, so the request cannot
connect. A connection refusal does not consume the single-use invitation
token.

Start the API and leave it running:

```bash
make run
```

Then retry `POST /api/v1/auth/invitations/accept` with the invitation token and
password in the JSON body. Do not rerun `make tenant-setup`; the existing
invitation remains valid until accepted, revoked, or expired. If `make run`
fails, resolve its startup error first and preserve the invitation.

## `make run` rejects SHARED mode because service authentication is enabled

### Symptom

Application startup stops with an error similar to:

```text
Tenancy mode 'SHARED' requires app.security.service-auth.enabled=false;
service-client credentials are not tenant-scoped.
```

### Cause and fix

`SHARED` mode does not support service-to-service authentication because
service-client credentials are not tenant-scoped. A fresh database does not
reset the local `config/application.yml`, and `make tenant-setup` provisions
the tenant without changing that file. Therefore, tenant setup can succeed
while the existing runtime configuration still prevents the API from starting.

Edit `config/application.yml`, preserve the rest of the configuration, and set:

```yaml
app:
  security:
    service-auth:
      enabled: false
```

Alternatively, rerun `make setup`, select `SHARED`, and accept the prompt to
disable service-to-service authentication. Replacing the configuration file
requires entering the other settings again.

Then run `make run` again. **Do not rerun `make tenant-setup` or drop the
database:** the successful tenant setup and invitation remain in place. If the
error persists after setting this option to `false`, check for environment
variables or profile-specific configuration overriding it, and share sanitized
startup logs without credentials or invitation tokens.

## Invitation acceptance returns `X-Tenant-Key is required`

In `SHARED` mode, `POST /api/v1/auth/invitations/accept` is exempt from the
tenant-header requirement because the invitation token identifies the tenant.
Send the exact endpoint path with a JSON body containing `token` and
`password`; do not put the invitation token in `X-Tenant-Key`. The acceptance
request does not need that header.

If the exact request still returns this error, verify the HTTP method and path,
including any application context path, trailing slash, or punctuation copied
after the URL. The URL must end exactly with `/api/v1/auth/invitations/accept`.
The filter only exempts that path; another path is treated as an ordinary
tenant API request and requires the actual tenant key in `X-Tenant-Key`. Do
not share the invitation token when asking for help.

## Login returns `Invalid tenant key`

Use the tenant's `tenant_key` value in `X-Tenant-Key`, not its display name or
UUID. For example, if the database row is `tenant_key = 'unique'` and
`display_name = 'Elsyah'`, send `X-Tenant-Key: unique`. Tenant keys must be
lowercase and may contain letters, numbers, underscores, or hyphens.

## `make tenant-setup` reports `Tenant key already exists`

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
