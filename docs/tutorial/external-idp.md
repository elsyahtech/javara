# Tutorial: Accept access tokens from an external IdP

Configure JAVARA to validate user access tokens issued by an OIDC provider.

## Before you start

Have these values from your IdP:

- The exact issuer URL (`iss` claim).
- The API audience (`aud` claim).
- The exact user subject (`sub` claim).
- A verified user email and an access token signed with RS256.
- The JWKS URL, unless the issuer supports OIDC discovery.

This tutorial uses `SINGLE` mode. For a shared deployment, use the
[shared-tenant onboarding guide](../guide/shared-tenant-onboarding.md#external-idp-setup-alternative).

## 1. Select the external-authentication modules

Run `make setup` and select:

- Built-in authentication API: `N`.
- Resource-server token validation: `Y`.
- Identity management: `Y`.
- Rate limiting: `N`.
- Service-to-service authentication: `N`.
- Organization mode: `SINGLE`.
- Token transport: `BEARER`.

The wizard writes `config/application.yml`. It does not collect IdP settings.

## 2. Add the trusted provider

In the existing `app.security` section, add your provider. Do not add a second
`app` or `security` key:

```yaml
external-idp:
  enabled: true
  providers:
    - id: company-idp
      issuer-uri: https://identity.example.com/tenant
      jwk-set-uri: https://identity.example.com/tenant/keys
      audiences:
        - javara-api
      authorization-mode: JAVARA_ROLES
      provisioning-mode: ADMIN
      email-claim: email
      email-verified-claim: email_verified
  bootstrap-admin:
    enabled: true
    issuer-uri: https://identity.example.com/tenant
    subject: "<EXACT_USER_SUBJECT>"
    email: admin@example.com
    tenant-key: default
    platform-administrator: false
```

Replace the example issuer, JWKS URL, audience, subject, and email. Omit
`jwk-set-uri` if your issuer supports OIDC discovery. The subject must exactly
match the user's signed `sub` claim. Keep the provider configuration private.

## 3. Start JAVARA and test the token

Start the application:

```bash
make run
```

The first startup creates the configured external bootstrap administrator.
After that, disable `bootstrap-admin.enabled` and restart.

Get an **access token** from your IdP, then call:

```bash
curl -i http://localhost:8080/api/v1/users \
  -H "Authorization: Bearer <IDP_ACCESS_TOKEN>"
```

Expect `200 OK`. A wrong issuer, audience, signature, subject link, or expired
token is rejected. Do not send an ID token in place of an access token.

See the [external IdP guide](../guide/external-idp-integration.md) for provider
validation rules and identity linking.
