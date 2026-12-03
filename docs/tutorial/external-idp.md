# Tutorial: Accept access tokens from an external IdP

## What you will do

Start a local Keycloak identity provider, configure JAVARA to trust it, and
call JAVARA with a Keycloak-issued access token. You can use the JAVARA steps
with another OIDC provider after collecting that provider's values.

**Difficulty:** Advanced | **Time:** About 30-45 minutes, plus image download
**Additional requirements:** Docker, internet access to download the Keycloak
image, a browser, and available ports `8180` and `8080`.

## Before you start

- Install Docker and make sure Docker is running.
- Make sure ports `8180` and `8080` are available for the test IdP and JAVARA.
- Use a fresh local JAVARA installation with a disposable `SINGLE` database.
  Follow [First Run](first-run.md) to clone the repository and install local
  services. Stop before the first API exercise; this tutorial selects a
  different authentication profile.
- This tutorial uses Keycloak in local development mode. It is not a
  production IdP setup. Do not use the sample passwords or HTTP URLs outside
  your own computer.

This tutorial uses `SINGLE` mode. For a shared deployment, use the
[shared-tenant onboarding guide](../guide/shared-tenant-onboarding.md#external-idp-setup-alternative).

## 1. Start a local Keycloak server

Open a terminal and start Keycloak in a local test container:

```bash
docker run --name javara-keycloak \
  -p 8180:8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin \
  -e KC_BOOTSTRAP_ADMIN_PASSWORD='Local-Only-Keycloak-9!' \
  quay.io/keycloak/keycloak:26.3.3 \
  start-dev
```

Keep this terminal open. The password above is only a disposable local
example. Do not reuse it, expose port `8180` to the internet, or use
`start-dev` for production.
If you stop this container and need to continue later, run
`docker start -a javara-keycloak` to start the same test server again.

Open `http://localhost:8180/admin` in a browser and sign in with username
`admin` and the local password from the command. In the administration
console:

1. Open the realm selector and choose **Create realm**. Name it
   `javara-local`, then create it.
2. Open **Clients**, choose **Create client**, select **OpenID Connect**, and
   create a client with ID `javara-api`. This is the audience name JAVARA
   will expect; it is not used to sign in.
3. Create another **OpenID Connect** client with ID `javara-local-test`.
   Turn **Client authentication** off so it is a public test client. In its
   capability settings, enable **Direct access grants** and save. This
   password-based token flow is only for the local tutorial.
4. Open `javara-local-test`'s **Client scopes** tab and its dedicated scope.
   Add a mapper of type **Audience**. Set **Included Client Audience** to
   `javara-api`, enable **Add to access token**, disable **Add to ID token**,
   and save. This makes the access token intended for JAVARA's API.
5. Open **Users**, create a user with username `javara-user` and email
   `javara-user@example.test`. Mark the email as verified. Open that user's
   **Credentials** tab, set a local test password, and turn **Temporary**
   off. Record the user's displayed **ID**; this is the stable subject that
   JAVARA will link.

## 2. Select the external-authentication modules

From the JAVARA repository root, run:

```bash
make setup
```

Select:

- Built-in authentication API: `N`.
- Resource-server token validation: `Y`.
- Identity management: `Y`.
- Rate limiting: `N`.
- Service-to-service authentication: `N`.
- Organization mode: `SINGLE`.
- Token transport: `BEARER`.

The wizard writes `config/application.yml`. It does not collect the Keycloak
settings below. If it asks to replace an existing configuration, continue
only when this is the disposable local installation for this tutorial.

## 3. Add the trusted provider

Merge these values into `config/application.yml`. If `app:` or `security:`
already exists, add only the `external-idp:` child under that existing
section; do not create duplicate keys:

```yaml
app:
  security:
    external-idp:
      enabled: true
      providers:
        - id: company-idp
          issuer-uri: http://localhost:8180/realms/javara-local
          jwk-set-uri: http://localhost:8180/realms/javara-local/protocol/openid-connect/certs
          audiences:
            - javara-api
          authorization-mode: JAVARA_ROLES
          provisioning-mode: ADMIN
          email-claim: email
          email-verified-claim: email_verified
      bootstrap-admin:
        enabled: true
        issuer-uri: http://localhost:8180/realms/javara-local
        subject: "<KEYCLOAK_USER_ID>"
        email: javara-user@example.test
        tenant-key: default
        platform-administrator: false
```

Use these local Keycloak values:

- The issuer is `http://localhost:8180/realms/javara-local`.
- The JWKS URL is
  `http://localhost:8180/realms/javara-local/protocol/openid-connect/certs`.
- The audience is `javara-api`.
- Replace `<KEYCLOAK_USER_ID>` with the **ID** recorded from the Keycloak
  user's details. It is the token's `sub` value; do not use the email.
- Keep the email exactly `javara-user@example.test` in both Keycloak and this
  configuration.

The HTTP issuer and JWKS URLs are allowed only for `localhost` development.
For another IdP, collect its issuer, JWKS URL, API audience, stable subject,
and verified email from its administrator or OIDC metadata. Use an **access
token** signed with `RS256`, not an ID token.

## 4. Start JAVARA and disable one-time bootstrap

Start the application for the first time so JAVARA can create the configured
external administrator:

```bash
make run
```

The first startup creates the configured external bootstrap administrator.
After startup has completed, stop JAVARA with `Ctrl+C` in this terminal.
In `config/application.yml`, change `bootstrap-admin.enabled` to `false`.
This prevents the bootstrap account from being recreated on a later
installation. Start JAVARA again:

```bash
make run
```

## 5. Get a Keycloak access token and test it

Request a token from the local Keycloak realm:

```bash
read -r -s -p "Keycloak user password: " KEYCLOAK_USER_PASSWORD
printf '\n'
curl -sS -X POST \
  http://localhost:8180/realms/javara-local/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  --data-urlencode "grant_type=password" \
  --data-urlencode "client_id=javara-local-test" \
  --data-urlencode "username=javara-user" \
  --data-urlencode "password=$KEYCLOAK_USER_PASSWORD"
unset KEYCLOAK_USER_PASSWORD
```

Enter the local password you set in Keycloak. The response is JSON; copy
only its `access_token` value and keep it private. This local tutorial uses
Keycloak's password grant to keep the steps short. Do not enable this grant
for a production browser or mobile client. The password prompt hides typing
and avoids shell history, but run this only on your own local computer.

Enter the token without putting it into shell history:

```bash
read -r -s -p "Paste the Keycloak access token: " IDP_ACCESS_TOKEN
printf '\n'
printf 'url = "http://localhost:8080/api/v1/users"\nheader = "Authorization: Bearer %s"\n' \
  "$IDP_ACCESS_TOKEN" | curl --config -
unset IDP_ACCESS_TOKEN
```

Expect `200 OK`. This confirms that JAVARA accepted the token's signature,
issuer, audience, and explicit subject link. If you use another IdP, replace
the local URLs and values with that provider's values.

An incorrect issuer, audience, signature, subject link, or expired token is
rejected. Do not send an ID token in place of an access token.

See the [external IdP guide](../guide/external-idp-integration.md) for provider
validation rules and identity linking.

## 6. Remove the local Keycloak test server when finished

If you no longer need this disposable Keycloak realm, stop the terminal
running it with `Ctrl+C`, then remove only the named test container:

```bash
docker rm javara-keycloak
```

This deletes the local demo realm and its test users. Keep the container if
you want to continue testing; start it again later with
`docker start -a javara-keycloak`.
