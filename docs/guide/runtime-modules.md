# Runtime modules

## Module selection and dependencies

JAVARA uses one application artifact. Runtime switches activate only the
selected built-in modules; they do not remove code from the package. The
built-in auth, resource-server, and rate-limiting modules default to `true`;
identity management is opt-in and defaults to `false`:

```yaml
app:
  features:
    auth-api: true
    resource-server: true
    rate-limiting: true
    identity-management: false
  security:
    service-auth:
      enabled: true
```

`make setup` asks which modules to enable and requests only their required
settings. It fails before writing the file if the selection is inconsistent.
The dependency rules are:

- `auth-api` requires `resource-server`. In production-like profiles, it also
  requires email delivery for verification, MFA, and recovery messages.
- `identity-management` requires `resource-server` and enables JAVARA's user,
  tenant-membership, role, and external-identity administration APIs when the
  built-in `auth-api` is disabled.
- `service-auth` (`app.security.service-auth.enabled`) requires
  `resource-server`.
- Authentication rate limiting applies to JAVARA's built-in auth routes and
  requires Redis only when at least one limiter is enabled. It is inactive when
  `auth-api` is off.
- External IdP mode requires `auth-api: false`, `resource-server: true`,
  `identity-management: true`, and `service-auth: false`. These settings are
  validated at startup; contradictory combinations fail fast.

To keep JWT protection while removing JAVARA's registration, login, account,
and service-client management APIs, use:

```yaml
app:
  features:
    auth-api: false
    resource-server: true
    rate-limiting: false
  security:
    service-auth:
      enabled: false
    jwt:
      transport: BEARER
  email:
    enabled: false
```
