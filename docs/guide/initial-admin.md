# Initial administrator

## Initial ADMIN account

The bootstrap settings are:

```yaml
app:
  security:
    bootstrap-admin:
      enabled: true
      email: admin@example.com
      password: "<provide-a-strong-local-secret>"
```

The account is created only when the configured email is unused. Once the
ADMIN can sign in, disable bootstrap and remove its password from the config.
Bootstrap does not promote a USER account to ADMIN.
