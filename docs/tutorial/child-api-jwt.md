# Tutorial: Connect a child API to JAVARA JWTs

Publish JAVARA's public signing keys and configure an API you own to validate
its access tokens.

## Before you start

- Complete the [first API tutorial](first-api-workflow.md).
- Have a child API that you can configure and restart.
- Use a stable issuer URL reachable by both JAVARA and the child API.

## 1. Configure the issuer

Run:

```bash
make jwt-setup
```

Enter the public JAVARA URL and audience `javara-api`. For local testing, use
`http://localhost:8080` only when both applications can reach that address.
For a deployed environment, use the stable HTTPS URL.

Restart JAVARA:

```bash
make run
```

## 2. Check the public key set

```bash
curl -i http://localhost:8080/.well-known/jwks.json
```

Expect `200 OK` and a JSON Web Key Set containing a public RSA key and `kid`.
The JWKS endpoint does not expose the private key.

## 3. Configure the child API

Set these trusted values in the child API's own configuration:

- **JWKS URL:** `http://localhost:8080/.well-known/jwks.json`
- **Issuer:** the exact URL entered in `make jwt-setup`
- **Audience:** `javara-api`
- **Algorithm:** `RS256`

Require the scope or permission needed by each route. Do not copy JAVARA's
private key into the child API.

Use the Spring Security, Go, or Python example in the
[child API JWT guide](../guide/jwt-integration.md) to add validation for your
framework. Give read and write methods different scopes: for example,
`orders:read` for `GET` and `HEAD`, and `orders:write` for `POST`, `PUT`,
`PATCH`, and `DELETE`. Do not protect every method under `/api/orders/**`
with the read scope.

For Go, initialize the JWKS resolver once when the child API starts and reuse
it in the request middleware. Do not create a resolver or fetch JWKS from each
request's token-parsing function.

## 4. Test the child API

Get a Bearer access token by signing in to JAVARA. Call a protected route in
your child API:

```bash
curl -i https://your-child-api.example/api/orders \
  -H "Authorization: Bearer <JAVARA_ACCESS_TOKEN>"
```

Expect the route's success response for a token with the required permission.
An invalid or missing token should return `401`; a valid token without the
required permission should return `403`.
