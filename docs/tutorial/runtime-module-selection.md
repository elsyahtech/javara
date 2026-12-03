# Tutorial: Select JAVARA runtime modules

## What you will do

Use this tutorial to choose which APIs JAVARA starts. Module switches do not
remove code from the application package.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes

## Before you start

Use a local development database. Back up `config/application.yml` before
changing module settings.

## 1. Choose a module profile

Edit the existing `app.features` and `app.security.service-auth` sections in
`config/application.yml`. Do not add a second `app` key.

### Built-in user authentication

Use this profile for registration, login, account recovery, and user
administration:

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

### External IdP with JAVARA user administration

Use this profile when an external identity provider issues user tokens:

```yaml
app:
  features:
    auth-api: false
    resource-server: true
    rate-limiting: false
    identity-management: true
  security:
    service-auth:
      enabled: false
```

This profile also needs a trusted external IdP configuration. Follow the
[external IdP tutorial](external-idp.md).

## 2. Restart and check routes

Restart JAVARA after changing the file:

```bash
make run
```

With `auth-api: false`, built-in login and registration routes return
`404 Not Found`. With `identity-management: true`, user read routes are
registered but still require a valid token and permission; without a token,
`GET /api/v1/users` returns `401`.

`resource-server` validates tokens; it does not issue them. See the
[runtime modules guide](../guide/runtime-modules.md) for module dependencies
and other supported combinations.
