# Tutorial: Keep user administration without local login

## What you will do

Keep JAVARA's user read and administration APIs while disabling its built-in
login and registration routes.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes

## Before you start

- Complete the [external IdP tutorial](external-idp.md).
- Confirm the IdP-issued Bearer token can access `GET /api/v1/users`.
- Back up `config/application.yml`.

## 1. Check the module settings

In the existing `app.features` section, set:

```yaml
auth-api: false
resource-server: true
identity-management: true
```

Keep `app.security.service-auth.enabled: false` for this external-user
configuration. Restart JAVARA:

```bash
make run
```

## 2. Check which routes remain

Built-in login is disabled:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login
```

Expect `404 Not Found`.

User reads remain available but require an accepted token and permission:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <IDP_ACCESS_TOKEN>"
```

With the linked administrator token, expect `200 OK`. Without a token, expect
`401`; with a token lacking `users:read`, expect `403`.

Identity management does not create login tokens. Use the IdP for sign-in and
the [external identity API guide](../guide/external-idp-integration.md) for
linking and provisioning accounts.
