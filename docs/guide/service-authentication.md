# Service-to-service authentication

JAVARA provides OAuth 2.0 Client Credentials for backend services. Service
clients are separate from user accounts and can receive only configured
scopes; service tokens do not contain user `ADMIN` or `USER` roles.

## Configure the module

Service authentication is enabled by default and can be disabled independently:

```properties
app.security.service-auth.enabled=true
app.security.service-auth.access-token-ttl=5m
app.security.service-auth.allowed-scopes[0]=service.read
app.security.service-auth.write-scope-enabled=false
app.security.jwt.issuer=https://auth.example.com
app.security.jwt.audience=javara-api
```

User and service access tokens share the issuer and audience configured under
`app.security.jwt`. Set the public issuer to a stable HTTPS URL and configure
it with `make jwt-setup`; see the
[cross-service JWT integration guide](jwt-integration.md) for JWKS and
downstream validation. The default local issuer is `http://localhost:8080`.
The service-token lifetime defaults to five minutes (maximum one hour), and
the default scope allowlist contains only `service.read`. Configure only the
scopes required by your services. `write-scope-enabled` defaults to `false`;
set it to `true` to add `service.write` to the effective allowlist. When false,
`service.write` is rejected even if it appears in `allowed-scopes`. This
dedicated switch does not enable any other scopes. The effective allowlist is
also checked at the client-credentials token endpoint and when JAVARA validates
service JWTs, so disabling the switch blocks new `service.write` grants and
rejects existing `service.write` tokens locally without modifying registered
client rows. The setting is per-instance and takes effect after restart; apply
the same value to every issuer and resource-server instance before considering
the scope disabled. During a rolling change, an instance still running with the
old value retains the old policy.

Re-enabling the switch restores the stored client scopes as eligible again.
An unexpired token from an unchanged active client may therefore become valid
again. For permanent emergency invalidation, revoke the affected client and
provision a replacement after restoring the desired policy. Flyway creates the
PostgreSQL-backed OAuth client and authorization tables.

When `app.security.service-auth.enabled=false`, the authorization endpoint and
the administrative service-client API are not registered. User cookie/Bearer
authentication remains available.

Service clients are not tenant-bound. For a `SHARED` deployment, keep this
setting disabled. Shared mode also rejects service-client JWTs, including
tokens issued before service authentication was disabled.

## Provision and manage credentials

An authenticated user with the `ADMIN` role can provision a client:

```http
POST /api/v1/service-clients
Authorization: Bearer <admin-user-access-token>
Content-Type: application/json

{"name":"inventory sync","scopes":["service.read"]}
```

List clients with
`GET /api/v1/service-clients?page=0&size=20`. The response is paginated and
contains the client ID, name, scopes, creation time, and active/revoked status;
it never includes a client secret. Page indices start at zero and page size
must be between 1 and 100. Listing requires the same `service-clients:manage`
permission as other client-management operations.

Update a client with
`PUT /api/v1/service-clients/{clientId}` and send the complete editable
representation:

```http
PUT /api/v1/service-clients/{clientId}
Authorization: Bearer <admin-user-access-token>
Content-Type: application/json

{"name":"inventory sync","scopes":["service.write"]}
```

Both `name` and `scopes` are required. The client ID and secret are unchanged;
the response contains only the updated summary, never the secret. Scopes must
be in `app.security.service-auth.allowed-scopes`. When the scopes change,
JAVARA advances that client's token revision and immediately rejects every
previously issued service access token for that client, including tokens whose
scope is still present. Obtain a new token with the existing client secret and
the updated scopes. A name-only change with an unchanged scope set does not
invalidate tokens. Updating a revoked client does not reactivate it.

Immediate invalidation is enforced by JAVARA's own resource-server validation.
An independent downstream API that only verifies the JWT signature and claims
cannot see the current client revision and may continue accepting an older
token until its `exp`; such APIs need an online revision/revocation check to
enforce immediate invalidation too.

The response contains a generated `clientId` and `clientSecret`. The secret is
returned only during provisioning or rotation; persist it in a secret manager
immediately. PostgreSQL stores only a BCrypt-encoded secret. Provisioning
scopes not present in `allowed-scopes` is rejected.

Rotate a secret with
`POST /api/v1/service-clients/{clientId}/rotate`. The previous secret stops
authenticating immediately, and the new secret is shown once. Revoke a client
with `DELETE /api/v1/service-clients/{clientId}`. Revocation disables further
token grants and causes this application to reject that client's outstanding
JWTs. Rotation is rejected after revocation, and metadata updates do not
reactivate the client. A client cannot be re-enabled; provision a new client
instead. A successful revoke returns HTTP `200` with the standard JAVARA
`ApiResponse` envelope and a `Service client revoked successfully` message.

All management operations require an administrator user token. Never expose
client secrets in browser applications, URLs, source control, or logs.

## Request an access token

Clients authenticate with HTTP Basic (`client_secret_basic`) at the standard
OAuth token endpoint:

```sh
curl --user "$CLIENT_ID:$CLIENT_SECRET" \
  --data-urlencode 'grant_type=client_credentials' \
  --data-urlencode 'scope=service.read' \
  https://api.example.com/oauth2/token
```

Only the `client_credentials` grant is registered. Refresh tokens and
interactive/authorization-code grants are not issued. The response follows
OAuth 2.0 token-response conventions and includes `access_token`, `token_type`,
`expires_in`, and the granted `scope`.

Use the token as a Bearer token when calling protected APIs. Resource-server
authentication maps each granted scope to `SCOPE_<scope>` (for example,
`SCOPE_service.read`) for Spring authorization rules. Service principals are
distinguished by the `principal_type=service` and `client_id` JWT claims; they
receive no user roles. Resource APIs should authorize the narrowest required
scope rather than treating an authenticated service as an administrator.

Access tokens are signed with JAVARA's RSA key when asymmetric signing is
configured and are self-contained. In this application, client revocation is
checked against the PostgreSQL client record when service tokens are
validated. Independent resource servers that only validate signatures and
claims can continue to accept an already-issued token until its expiration.
