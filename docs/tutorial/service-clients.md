# Tutorial: Issue a service-client token

## What you will do

Create an OAuth service client and request a client-credentials access token.
Service clients are for backend services, not browser or user sign-in.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes

## Before you start

- Complete the [first API tutorial](first-api-workflow.md). Choose
  `SINGLE` mode, `BEARER` token transport, and enable service-to-service
  authentication in the installer.
- Do not use `SHARED` mode; it does not support service clients.
- Sign in as ADMIN and keep the access token available. The management API
  uses an `Authorization` header.

## 1. List existing clients

List service clients using the ADMIN user's access token:

```bash
curl -i "http://localhost:8080/api/v1/service-clients?page=0&size=20" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>"
```

Expect `200 OK` with client IDs, names, scopes, creation times, active/revoked
status, and pagination metadata. This endpoint never returns client secrets.

## 2. Create a client

Request a client with the default allowed scope:

```bash
curl -i -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"name":"local inventory sync","scopes":["service.read"]}'
```

Expect `201 Created`. Copy `clientId` and `clientSecret` from the response
now; JAVARA shows the secret only once. Keep both values private.

## 3. Request a token

Set the returned credentials in your terminal without adding the secret to
shell history:

```bash
read -r -p "Client ID: " CLIENT_ID
```

Request an access token:

```bash
curl -i --user "$CLIENT_ID" \
  --data-urlencode "grant_type=client_credentials" \
  --data-urlencode "scope=service.read" \
  http://localhost:8080/oauth2/token
```

When curl asks for the password, enter the client secret. The input is not
shown while typing.

Expect `200 OK` with `access_token`, `token_type`, `expires_in`, and
`scope`. Keep the token private. Use it as a Bearer token in a downstream API
that authorizes `service.read`; JAVARA does not treat it as a user ADMIN token.

## 4. Update client name or scopes

Send both editable fields. This example replaces the scope set with
`service.write`:

```bash
curl -i -X PUT "http://localhost:8080/api/v1/service-clients/$CLIENT_ID" \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"name":"local inventory sync","scopes":["service.write"]}'
```

Expect `200 OK`. The client secret stays unchanged; the response contains no
secret. Changing scopes invalidates all previously issued tokens immediately
when they are presented to JAVARA. Request a new token with the same secret
and an allowed updated scope. Downstream APIs that only validate JWT
signatures offline may still accept old tokens until expiry; see the
[service authentication guide](../guide/service-authentication.md) for this
boundary and for rotation/revocation behavior.
