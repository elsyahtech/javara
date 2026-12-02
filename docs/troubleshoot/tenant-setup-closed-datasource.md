# `make tenant-setup` reports that the HikariDataSource is closed

## Symptoms

The command prints that the tenant was created and an invitation was sent,
then exits with an error similar to:

```text
HikariDataSource ... has been closed
```

## Cause and impact

This occurred when the tenant-setup command closed the Spring application
context before all startup checks had finished. The tenant and invitation
were provisioned before that shutdown error. If the success messages appeared,
treat the operation as complete; the non-zero command exit does not mean the
tenant creation was rolled back.

The current fix runs the tenancy-mode check before tenant provisioning and
closes the application context only after all startup runners have completed.
It does not require a database reset or a new migration.

## What to do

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
