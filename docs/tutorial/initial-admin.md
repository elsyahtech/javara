# Tutorial: Disable bootstrap administrator creation

## What you will do

Keep the ADMIN account created during installation, but stop JAVARA from
creating it again on a future empty database.

**Difficulty:** Intermediate | **Time:** About 10-15 minutes

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Sign in as the bootstrap ADMIN and confirm it can access the API.
- Keep the ADMIN email and password available for a final login check.

## 1. Stop JAVARA and edit the local configuration

Stop the API with `Ctrl+C` in the terminal where it is running. Open
`config/application.yml` and change the existing bootstrap section to:

```yaml
app:
  security:
    bootstrap-admin:
      enabled: false
```

Remove the bootstrap `email` and `password` entries. Do not add a second
`bootstrap-admin` section elsewhere in the file.

## 2. Restart and verify the ADMIN account

Start JAVARA again:

```bash
make run
```

Sign in with the same ADMIN email and password. Expect `200 OK` with an access
token. The existing account remains active; `enabled: false` only disables
bootstrap creation. On a future empty database, JAVARA will not create an
ADMIN automatically, so plan a separate administrator-provisioning process.

See the [initial administrator guide](../guide/initial-admin.md) for bootstrap
conditions and configuration details.
