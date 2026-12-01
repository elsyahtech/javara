# Tutorial: Issue a service-client token

Create an OAuth service client and request a client-credentials access token.
Service clients are for backend services, not browser or user sign-in.

## Before you start

- Use a `SINGLE` installation with `auth-api`, `resource-server`, and
  service authentication enabled.
- Do not use `SHARED` mode; it does not support service clients.
- Sign in as ADMIN and keep the access token available.

## 1. Create a client

Request a client with the default allowed scope:

```bash
curl -i -X POST http://localhost:8080/api/v1/service-clients \
  -H "Authorization: Bearer <ADMIN_ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"name":"local inventory sync","scopes":["service.read"]}'
```

Expect `201 Created`. Copy `clientId` and `clientSecret` from the response
now; JAVARA shows the secret only once. Keep both values private.

## 2. Request a token

Set the returned credentials in your terminal without adding the secret to
shell history:

```bash
read -r -p "Client ID: " CLIENT_ID
read -r -s -p "Client secret: " CLIENT_SECRET
printf '\n'
```

Request an access token:

```bash
curl -i --user "$CLIENT_ID:$CLIENT_SECRET" \
  --data-urlencode "grant_type=client_credentials" \
  --data-urlencode "scope=service.read" \
  http://localhost:8080/oauth2/token
```

Expect `200 OK` with `access_token`, `token_type`, `expires_in`, and
`scope`. Keep the token private. Use it as a Bearer token in a downstream API
that authorizes `service.read`; JAVARA does not treat it as a user ADMIN token.

See the [service authentication guide](../guide/service-authentication.md)
for rotation, revocation, and token validation.
