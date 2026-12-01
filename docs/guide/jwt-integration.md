# Child API integration: validate JAVARA JWTs

This guide is for developers connecting an API they own (a “child API”) to
JAVARA. It covers the API's trust configuration, request handling, and minimum
validation checks. The child API validates tokens; it does not ask JAVARA's
private key to sign tokens. The examples are starting points, not generated
client SDKs; adapt them to the child API's framework and test its error
handling and authorization before deployment.

## End-to-end flow

The diagram shows both user and service token flows, plus how a child API
retrieves verification keys and applies authorization:

![End-to-end flow from client authentication through JAVARA JWT issuance and child API validation](javara-child-api-e2e.svg)

JAVARA can issue access tokens for its own APIs and registered service clients.
Child APIs validate those tokens with JAVARA's public JWKS; they never need
JAVARA's private signing key or a shared HMAC secret.

## Configure JAVARA as the issuer

Run the setup wizard, then configure the public URL and audience:

```bash
make setup
make jwt-setup
```

Use the stable HTTPS URL that clients and APIs can reach as the issuer. The
issuer must exactly match the JWT `iss` value. The setup command creates
`config/jwt.yml` and, when needed, an RSA keypair in `config/security/`.
Runtime configuration and the private key are Git-ignored. Keep backups of
private keys in a protected secret store; never share them with downstream
services.

The default audience is `javara-api`. JAVARA currently configures one audience
for both user and service access tokens; downstream APIs must validate that
exact value. Per-API audiences and token exchange are not implemented yet, so
the current audience does not isolate one child API from another. Use narrow
scopes and short token lifetimes, and do not claim per-resource audience
isolation until that capability is added.

## Publish and validate the signing key

After starting JAVARA, the public key set is available without authentication:

```bash
curl https://auth.example.com/.well-known/jwks.json
```

The response contains the active public key and any configured previous public
keys. It includes the key ID (`kid`), RSA modulus and exponent, and never
includes the private RSA parameter. Configure each child API's standard JWKS
URL support to use:

```text
https://auth.example.com/.well-known/jwks.json
```

The API must restrict accepted algorithms to `RS256`, verify the signature,
require the exact configured `iss` and `aud`, and enforce `exp` (and `nbf` if
present). It must select keys by `kid` and refresh the JWKS according to its
library's cache policy. Do not fetch a key URL supplied by an untrusted token.

The current setup does not publish OpenID Provider discovery metadata and does
not implement Authorization Code + PKCE or OIDC login. This guide describes
JWT issuance and resource-server validation, not a complete OIDC provider.

## Child API integration steps

1. **Choose a stable JAVARA issuer URL.** Configure it once with
   `make jwt-setup`; it must be reachable by both token clients and child APIs.
   The exact value is the token's `iss`.
2. **Configure the child API with trusted values.** Set the JWKS URL, issuer,
   audience, and allowed scopes in that API's deployment configuration or
   secret/configuration manager. Never read a JWKS URL from a token or request.
3. **Validate each Bearer token.** Verify its signature with an allowed `RS256`
   key selected by `kid`, then validate issuer, audience, expiry, and required
   claims. Reject invalid tokens; do not fall back to unsigned decoding or
   allow the request through when the JWKS endpoint is unavailable and no
   trusted cached key exists.
4. **Authorize each route.** Require the narrow scope needed by that route.
   Authentication alone is not authorization. Return `401` for missing or
   invalid credentials and `403` for a valid token without the required scope.
5. **Send the access token on requests.** Use
   `Authorization: Bearer <access-token>`. Obtain user tokens from the enabled
   JAVARA login flow or service tokens from the client-credentials flow; do
   not have the child API mint its own JAVARA-compatible token.

Example request:

```bash
curl --fail-with-body https://orders.example.com/api/orders \
  -H "Authorization: Bearer $JAVARA_ACCESS_TOKEN"
```

The child API should not treat `email` as a stable user key. A user token's
`sub` is a JAVARA user identifier; map it explicitly if the child API has its
own user database. Service tokens use `principal_type=service` and
`client_id`; authorize them by their granted scopes, not by user roles.

## Spring Security example

Add Spring Security's resource-server support to the child API. Configure a
direct JWKS URI because JAVARA does not currently expose OIDC discovery. The
example below validates issuer, signature, timestamps, audience, and
`orders:read` for read-only methods. Write methods require `orders:write`;
replace the example URLs and scopes with deployment values:

For a Spring Boot API, include the
`spring-boot-starter-oauth2-resource-server` dependency.

```java
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class ApiSecurityConfiguration {
    private static final String ISSUER = "https://auth.example.com";
    private static final String JWKS_URI =
            ISSUER + "/.well-known/jwks.json";
    private static final String AUDIENCE = "javara-api";

    @Bean
    JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(JWKS_URI)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> issuerAndTime =
                JwtValidators.createDefaultWithIssuer(ISSUER);
        OAuth2TokenValidator<Jwt> audience = jwt -> jwt.getAudience().contains(AUDIENCE)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Wrong audience", null));
        OAuth2TokenValidator<Jwt> requiredClaims = jwt ->
                jwt.getSubject() != null
                        && jwt.getId() != null
                        && jwt.getIssuedAt() != null
                        && jwt.getExpiresAt() != null
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "Required claim is missing", null));
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        issuerAndTime, audience, requiredClaims));
        return decoder;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:read")
                        .requestMatchers(HttpMethod.HEAD, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:read")
                        .requestMatchers(HttpMethod.POST, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:write")
                        .requestMatchers(HttpMethod.PUT, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:write")
                        .requestMatchers(HttpMethod.PATCH, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:write")
                        .requestMatchers(HttpMethod.DELETE, "/api/orders", "/api/orders/**")
                            .hasAuthority("SCOPE_orders:write")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer ->
                        resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }
}
```

Spring maps space-delimited `scope` values to
`SCOPE_<scope>` authorities by default. Add CSRF protection when the child API
authenticates browsers with cookies; this example is for stateless Bearer
tokens. The final `denyAll()` makes unlisted paths and methods fail closed.
Add an explicit matcher with the correct scope for every additional route;
do not replace it with a read scope shared across all methods.

## Go example

One option is [golang-jwt/jwt](https://github.com/golang-jwt/jwt) with
[MicahParks/keyfunc](https://github.com/MicahParks/keyfunc) for retrieving and
refreshing a configured JWKS. Pin and review dependency versions using your
normal Go dependency process:

```bash
go get github.com/golang-jwt/jwt/v5 github.com/MicahParks/keyfunc/v3
```

```go
package auth

import (
    "context"
    "errors"
    "fmt"
    "strings"
    "time"

    "github.com/golang-jwt/jwt/v5"
    "github.com/MicahParks/keyfunc/v3"
)

type JavaraClaims struct {
    Scope        string `json:"scope"`
    PrincipalType string `json:"principal_type,omitempty"`
    ClientID      string `json:"client_id,omitempty"`
    jwt.RegisteredClaims
}

type AccessTokenParser struct {
    jwks     keyfunc.Keyfunc
    issuer   string
    audience string
    cancel   context.CancelFunc
}

func NewAccessTokenParser(jwksURL, issuer, audience string) (*AccessTokenParser, error) {
    refreshContext, cancel := context.WithCancel(context.Background())
    jwks, err := keyfunc.NewDefaultOverrideCtx(
        refreshContext,
        []string{jwksURL},
        keyfunc.Override{
            HTTPTimeout:     5 * time.Second,
            RefreshInterval: time.Hour,
        },
    )
    if err != nil {
        cancel()
        return nil, fmt.Errorf("initialize JAVARA JWKS resolver: %w", err)
    }
    return &AccessTokenParser{
        jwks:     jwks,
        issuer:   issuer,
        audience: audience,
        cancel:   cancel,
    }, nil
}

func (parser *AccessTokenParser) ParseAccessToken(raw string) (*JavaraClaims, error) {
    claims := &JavaraClaims{}
    token, err := jwt.ParseWithClaims(
        raw,
        claims,
        parser.jwks.Keyfunc,
        jwt.WithValidMethods([]string{"RS256"}),
        jwt.WithIssuer(parser.issuer),
        jwt.WithAudience(parser.audience),
        jwt.WithExpirationRequired(),
        jwt.WithIssuedAt(),
    )
    if err != nil {
        return nil, fmt.Errorf("validate JAVARA access token: %w", err)
    }
    if token == nil || !token.Valid ||
        claims.Subject == "" ||
        claims.ID == "" ||
        claims.IssuedAt == nil ||
        claims.ExpiresAt == nil {
        return nil, errors.New("invalid JAVARA access token")
    }
    return claims, nil
}

func (parser *AccessTokenParser) Close() {
    parser.cancel()
}

func HasScope(claims *JavaraClaims, required string) bool {
    for _, scope := range strings.Fields(claims.Scope) {
        if scope == required {
            return true
        }
    }
    return false
}
```

At application startup, call `NewAccessTokenParser` once with the configured
JWKS URL, issuer, and audience. Treat initialization errors as startup errors.
Inject that parser into the authentication middleware and call
`ParseAccessToken` for each request; do not construct the resolver in the
request handler. After stopping the server and finishing in-flight requests,
call `Close()` to stop the library's background refresh goroutine.

The example sets a five-second JWKS HTTP timeout and refreshes the cached key
set hourly. Choose values that fit your key-rotation schedule and availability
requirements. `keyfunc` also rate-limits refresh attempts for an unknown `kid`
by default; account for that behavior when rotating keys. The JWKS URL must be
a trusted configuration value. Call `HasScope` for each protected operation.
Treat a missing or invalid token as `401`; a valid token without the
method-specific scope is `403`.

## Python example

For a Python API using [PyJWT](https://pyjwt.readthedocs.io/), configure
`PyJWKClient` with the fixed JAVARA JWKS URL and validate the algorithm,
issuer, audience, and required claims:

```bash
python -m pip install 'PyJWT[crypto]'
```

```python
import jwt

ISSUER = "https://auth.example.com"
AUDIENCE = "javara-api"
JWKS_URL = f"{ISSUER}/.well-known/jwks.json"
jwks_client = jwt.PyJWKClient(JWKS_URL)

def validate_access_token(raw_token: str) -> dict:
    signing_key = jwks_client.get_signing_key_from_jwt(raw_token)
    return jwt.decode(
        raw_token,
        signing_key.key,
        algorithms=["RS256"],
        issuer=ISSUER,
        audience=AUDIENCE,
        options={"require": ["exp", "iat", "sub", "jti"]},
    )

def has_scope(claims: dict, required: str) -> bool:
    return required in claims.get("scope", "").split()
```

Pin a maintained PyJWT version and follow its JWKS cache/refresh guidance.
After validation, check the exact required scope before executing the route.
Never use `options={"verify_signature": False}` for access control.

## Test the child API before deployment

Use a disposable JAVARA user or service client and test these cases:

| Case | Expected result |
|---|---|
| Valid JAVARA token with the route's required scope | Request is authorized |
| No token or malformed token | `401 Unauthorized` |
| Wrong signature, issuer, audience, or expired token | `401 Unauthorized` |
| Valid token without the required scope | `403 Forbidden` |
| Unknown `kid` and no trusted JWKS key available | Request is rejected |

Also verify that the API authorizes user and service tokens according to their
distinct principals, does not trust role/email headers, and does not log the
Bearer token. A downstream API that validates JWTs offline will not receive
immediate JAVARA revocation events; account for this residual access window
until `exp`.

## Token contract

JAVARA user access tokens include:

| Claim | Meaning |
|---|---|
| `iss` | Configured JAVARA issuer URL |
| `sub` | Stable JAVARA user UUID |
| `aud` | The configured audience, currently `javara-api` by default |
| `iat`, `exp` | Token issue and expiry timestamps |
| `jti` | Unique token identifier |
| `sid` | JAVARA session identifier |
| `scope` | Space-delimited snapshot of the user's current non-role authorities |
| `auth_time`, `amr` | Authentication time and methods |
| `email` | User email; informational, not a stable authorization identity |
| `tenant_id` | Selected JAVARA tenant when available |

Client-credentials tokens identify a service with `principal_type: service`,
`client_id`, and the configured service `scope`. They do not contain user roles.
JAVARA's own resource server verifies the token and checks the active service
client or user session. A downstream API validating only the signature and
claims cannot see immediate revocations; it may accept an already-issued token
until `exp`. Keep access-token lifetimes short and enforce authorization from
the validated scopes, not from `email` or a caller-supplied identity header.

### Optional claim aliases

`make jwt-setup` can add aliases to the config without changing token
semantics. Enter comma-separated `claim=source` pairs when prompted, for
example:

```text
external_user_id=sub,login_email=email
service_name=client_id
```

These are aliases of existing JAVARA claims, not arbitrary fields or user
profile storage. User sources are `sub`, `email`, `tenant_id`, `scope`,
`auth_time`, `amr`, `sid`, and `jti`. Service sources are `sub`, `client_id`,
`scope`, and `principal_type`. Standard and security-sensitive claim names
cannot be overwritten. If a configured source is unavailable for a token,
JAVARA rejects issuance instead of silently omitting the alias. These mappings
are deployment configuration; no custom values are stored in the database.

## Key rotation

Do not overwrite a signing key while tokens signed by it may still be in use.
For a rotation, prepare a new RSA pair and key ID in protected storage, keep the
old public key available, then update `config/jwt.yml` so the new key is active
and the old public key is listed under `verification-keys`. For example:

```yaml
app:
  security:
    jwt:
      active-key-id: "new-key-id"
      private-key-location: file:./config/security/jwt-private-new.pem
      public-key-location: file:./config/security/jwt-public-new.pem
      verification-keys:
        - key-id: "old-key-id"
          public-key-location: file:./config/security/jwt-public-old.pem
```

Restart JAVARA and confirm both keys appear in JWKS. Keep the old public key
published until every token signed with it has expired, then remove that
verification key and restart. `make jwt-setup` configures the initial issuer;
it does not automate rotation. Never put a private key in `verification-keys`.

## Child API authorization checklist

1. Obtain user tokens through JAVARA's enabled login flow, or service tokens
   through the documented OAuth client-credentials flow.
2. Verify RS256 signature, `kid`, issuer, audience, and time claims using the
   configured JWKS URL.
3. Require the exact scope needed by each endpoint. Reject missing or
   insufficient scopes.
4. Treat `sub` as a JAVARA identifier, not as a local database ID unless the
   API has an explicit mapping. Do not use email as the identity key.
5. Account for offline revocation: a standalone API has no immediate
   introspection or revocation propagation in this release.
6. Never log bearer tokens or expose them to browser storage unless the
   application's token-storage design explicitly requires it.
