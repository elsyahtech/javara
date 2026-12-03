# Authentication protection

## Authentication rate limits

Each endpoint has its own setting group. Defaults are enabled and can be
changed without editing Java code:

```yaml
app:
  middleware:
    rate-limit:
      login:
        enabled: true
        max-requests: 10
        window: 1m
        key-prefix: javara:local:login
      register:
        enabled: true
        max-requests: 5
        window: 1h
        key-prefix: javara:local:register
        notification-enabled: true
        notification-max-requests: 1
        notification-window: 15m
        notification-key-prefix: javara:local:register:email-notification
      refresh:
        enabled: true
        max-requests: 30
        window: 1m
        key-prefix: javara:local:refresh
```

The endpoint counters use the network address resolved for the request (the
direct network peer by default) and a fixed time window. Registration email
notifications also have a separate per-address cooldown. Their Redis key uses
a hash of the normalized email, scoped to the active tenant, rather than
storing the email itself. A suppressed email notification does not change the
generic registration or resend response. Use distinct key prefixes for
environments sharing Redis. Exceeded endpoint limits return `429` with a
`Retry-After` header. When any auth limiter is enabled, JAVARA checks Redis
connectivity and performs a rate-limit operation before accepting requests.
If Redis becomes unavailable after startup, a limited request returns `503`;
JAVARA does not silently bypass the endpoint limit. Redis is not required when
all limiters are disabled or `auth-api` is off. Redis connection and command
timeouts should be bounded; the generated setup uses two-second timeouts.
For recovery steps after an endpoint returns `429`, see
[Authentication rate-limit troubleshooting](../troubleshoot/authentication-rate-limit-429.md).

## Suspicious authentication and risk-based step-up

Suspicious-authentication controls are enabled by default. Configure them
separately with `make security-setup`; this writes only to the ignored
`config/security.yml` and adds its optional import to
`config/application.yml`. `make setup` and `make install` remain focused on
initial application configuration. Deployment configuration can override
security settings without changing Java code. The wizard also lets a
deployment configure session idle expiry, maximum session duration, and the
maximum concurrent sessions per user. Idle expiry defaults to enabled at 15
minutes; it can be disabled or set to a different duration. The maximum session
duration is enabled by default at 12 hours and can be disabled. When disabled,
the refresh-token TTL becomes the session's fixed maximum lifetime from login.
When enabled, the configured maximum session duration cannot exceed 12 hours.
In the YAML configuration, this option is named `absolute-lifetime-enabled`.
All four
suspicious-authentication signals are enabled by default:

1. Repeated failed password sign-ins (5 attempts in 10 minutes by default).
2. A successful sign-in from a different network source than the last successful
   sign-in for that account.
3. Repeated failed MFA verifications (5 attempts in 10 minutes by default).
4. Password changes and MFA enrollment, preference, or disable operations.

```yaml
# config/security.yml
app:
  security:
    session:
      idle-timeout-enabled: true
      idle-timeout: 15m
      absolute-lifetime-enabled: true
      absolute-lifetime: 12h
      max-concurrent-sessions: 5
    suspicious-authentication:
      enabled: true
      failed-login:
        enabled: true
        threshold: 5
        window: 10m
        lock-duration: 15m
        action: LOCK_AND_NOTIFY
      new-source:
        enabled: true
        action: NOTIFY
        lock-duration: 15m
      failed-mfa:
        enabled: true
        threshold: 5
        window: 10m
        lock-duration: 15m
        action: LOCK_AND_NOTIFY
      security-change:
        enabled: true
        action: NOTIFY
        lock-duration: 15m
```

Each signal can be disabled independently, or all can be disabled with the
top-level `enabled` switch. `action` accepts `NOTIFY`, `TEMPORARY_LOCK`, or
`LOCK_AND_NOTIFY`. Thresholds, time windows, and risk-step-up durations are
configurable; windows are limited to 24 hours and durations to 7 days.

Failed password and MFA attempts do not hard-lock an account. With
`TEMPORARY_LOCK` or `LOCK_AND_NOTIFY`, reaching the configured threshold marks
the account for additional verification for the configured duration. A correct
password during that period must complete the user's enrolled MFA; if none is
enrolled, JAVARA sends a one-time code to the account's verified email address.
The failed-authentication risk window is not extended by more failures, and
successful step-up or verified password recovery clears its failure counters
and risk state. Each MFA challenge still has its own attempt limit. If the
required step-up delivery method is unavailable or disallowed, sign-in fails
closed with a service-unavailable response until an operator restores the
configured method or the risk window expires.

`NOTIFY` reports failed-authentication patterns without requiring step-up.
By contrast, `TEMPORARY_LOCK` and `LOCK_AND_NOTIFY` for new-source or
security-change events still apply a temporary hard account lock. Administrative
emergency password reset is separately protected by the support-authorized
recovery flow. A hard lock can block legitimate sign-in, so configure its
duration deliberately. Configure proxy handling with `make server-setup`
before relying on client addresses behind a proxy; the default uses the direct
peer address. SMTP must be configured for alerts and email step-up. The
successful source is stored as a keyed hash, not a raw IP address, and
represents the network address rather than a device fingerprint. Only the most
recent successful source is compared.
