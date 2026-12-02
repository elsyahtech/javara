# `make run` rejects SHARED mode because service authentication is enabled

## Symptom

Application startup stops with an error similar to:

```text
Tenancy mode 'SHARED' requires app.security.service-auth.enabled=false;
service-client credentials are not tenant-scoped.
```

## Cause and fix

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
