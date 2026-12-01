# JWT and session configuration

For a JAVARA-issued token, configure the public issuer, API audience, and RSA
keypair with `make jwt-setup`. The command writes `config/jwt.yml`, which is
Git-ignored, and generates a local RSA keypair if one does not already exist.
Use that same key configuration whether built-in login or service credentials
issue tokens. Do not copy the private key to child APIs.

## Authentication tokens

JAVARA supports two token transports:

- `COOKIE` (default): login returns HttpOnly cookies for access and refresh.
  The browser adapter handles CSRF, refresh, and one retry after an expired
  access token.
- `BEARER`: login returns access and refresh tokens in the response.
  The client sends the access token using
  `Authorization: Bearer <access-token>`.

Select the transport with:

```yaml
app:
  security:
    jwt:
      transport: COOKIE
      access-token-ttl: 15m
      refresh-token-ttl: 30d
      refresh-token-rotation-enabled: true
```

JAVARA signs issued tokens with RS256 when asymmetric key locations are
configured. `make setup` and `make install` create a local RSA keypair;
`make jwt-setup` configures the public issuer URL and audience in
`config/jwt.yml`. Setup also generates a separate `internal-hmac-key` for
internal MFA verification and authentication-source fingerprinting. It is
not used to sign access tokens. For installations created before this key was
added, run `make jwt-setup` and restart JAVARA; startup fails fast if built-in
authentication is enabled without an internal HMAC key. Keep the runtime
configuration private; do not copy either secret key to child APIs. Child APIs
retrieve the public key set from `/.well-known/jwks.json`; see the
[cross-service JWT integration guide](jwt-integration.md).

The legacy Base64 HMAC `signing-key` remains available for development
compatibility. Production, staging, and prod profiles reject HMAC signing.
Migrate existing deployments to RSA before relying on JAVARA as a central
issuer.

`refresh-token-ttl` is the lifetime of a refresh token, but the session policy
can impose a shorter total lifetime:

- `absolute-lifetime-enabled: true` (the secure default) sets a maximum session
  duration measured from sign-in, using `absolute-lifetime` (12 hours by
  default, and at most 12 hours). Refreshing rotates the token but never moves
  that end time. Therefore `refresh-token-ttl: 30d` does not produce a 30-day
  session while the maximum session duration is set to 12 hours.
- `absolute-lifetime-enabled: false` makes the configured
  `refresh-token-ttl` the fixed maximum session lifetime from login. With the
  default `30d`, a session can last up to 30 days, but repeated refreshes do
  not extend that original deadline. The unused `absolute-lifetime` value is
  ignored in this mode.

The idle timeout is a separate rule: when enabled, inactivity can end a
session sooner than either total lifetime. Defaults are 15 minutes idle and a
12-hour maximum session duration. `make security-setup` lets each deployment
choose whether to enable idle expiry, the maximum session duration, and
refresh-token rotation.

Refresh-token rotation is enabled by default. When enabled, a successful
refresh returns a new refresh token and invalidates the old one; reuse of a
rotated token is treated as possible theft and revokes the user's active
sessions. When disabled, refresh returns the same refresh token and only issues
a new access token. Its expiry does not move: it remains fixed from login and
is also capped by the session's end time. Disabling rotation improves client
simplicity but removes replay detection; a stolen token can be reused until it
expires or its session is revoked. This option is independent of idle timeout
and maximum session duration.

Run `make security-setup` and restart JAVARA for the new settings to take
effect. A configuration change does not restore sessions that were already
revoked. For example, if refresh was attempted after an enabled idle timeout
had expired, JAVARA revoked that session; disabling idle expiry later cannot
make its old refresh token valid again.

Maximum session end times are saved when a session is created. Existing
sessions keep their saved end time after a configuration change; sign in again
to test the new maximum session duration setting. To test disabled idle expiry, wait
longer than the configured idle period but less than the session's fixed end
time. With the default 15-minute access-token lifetime, a protected request may
first return `401`; refreshing with the new session's current refresh token
should succeed if the session is otherwise valid. Do not retry a refresh token
that already returned `401`: a revoked-token reuse is treated as possible theft
and can revoke the user's other active sessions too.

### What each session setting does

These controls are independent. Changing one does not disable the others.
The defaults below favor a secure production baseline; `make security-setup`
lets each deployment choose different behavior and shows the main trade-off.

| Setting | Enabled | Disabled |
|---|---|---|
| `idle-timeout-enabled` (default `true`, 15 minutes) | A successful authenticated request or refresh updates the server's last-activity time. If the idle period passes, refresh is rejected with `401` and the session is revoked; the user must sign in again. | Inactivity alone does not end the session. An expired access token can still be refreshed while the session's total lifetime and other checks remain valid. This is more convenient for idle users, but an unattended session remains usable longer. |
| Maximum session duration (`absolute-lifetime-enabled`, default `true`, 12 hours) | The session has a fixed end time measured from sign-in. Refresh does not move it. When it ends, refresh is rejected and the user must sign in again, even if they were recently active. | `refresh-token-ttl` becomes the session's fixed maximum lifetime measured from sign-in (30 days by default). This is not a sliding window: refresh does not add another TTL. |
| `refresh-token-rotation-enabled` (default `true`) | Each successful refresh issues a new access token and a new refresh token. Save the new refresh token and discard the old one. Reusing an old, rotated token is treated as possible theft and can revoke the user's active sessions. | Each refresh issues a new access token but keeps the same refresh token. The client must keep using that token; its expiry does not move. Replay detection is unavailable, so a stolen token can be reused until it expires or the session is revoked. |

`max-concurrent-sessions` is a separate limit (five by default). At the limit,
a new login is rejected with `409`; JAVARA does not silently log out another
device.

The secure defaults are designed as a production-oriented baseline intended
to support ASVS Level 3 practices. Defaults do not certify a deployment or
guarantee that it meets ASVS Level 3: configuration choices, integrations,
operations, and independent verification still matter. Disabling a control
changes the protections active in that deployment and may affect its security
assessment. Choose settings for the users and risks involved; JAVARA provides
the controls and explains their effects, while the deployment owner decides
which behavior is appropriate.

Successful authenticated requests and successful refreshes update the
server-recorded last-activity time. This measures request activity, not
keyboard or mouse activity; background polling or token refreshes can keep a
session active while the user is away.

```yaml
app:
  security:
    session:
      idle-timeout-enabled: true
      idle-timeout: 15m
      absolute-lifetime-enabled: true
      absolute-lifetime: 12h
      max-concurrent-sessions: 5
```

Never commit signing keys or passwords.

The browser adapter is one optional client module under `sdk/browser`; it does
not change the HTTP API contract for native or service clients. Service-to-
service authentication is a separate OAuth 2.0 Client Credentials flow and
does not use user refresh tokens.

When refresh-token rotation is enabled, the client must replace the old
refresh token with the newly returned one. When disabled, keep using the same
refresh token; only the access token changes. Protected requests validate the
access token's active server-side session, so logout, password changes, account
disablement/deletion, and session termination reject an already-issued access
token on its next protected request. An access-token `401` does not always mean
the user must sign in: refresh may succeed if the session is still valid. The
API guide's [token-expiry scenarios](api-usage.md#what-happens-when-a-token-expires)
describes what clients should do for each outcome.
