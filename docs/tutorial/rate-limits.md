# Tutorial: Observe an authentication rate limit

## What you will do

Trigger a local login rate limit and inspect the response. Do not run this
exercise against a shared or production server.

**Difficulty:** Intermediate | **Time:** About 10-15 minutes

## Before you start

- Use the local Docker setup from the [first API tutorial](first-api-workflow.md).
- Confirm Redis is running and `rate-limiting` is enabled.
- Use a made-up email address; this exercise does not need a real account.

## 1. Lower the local login limit

Stop JAVARA. In `config/application.yml`, change the existing login limiter:

```yaml
login:
  enabled: true
  max-requests: 2
  window: 1m
  key-prefix: javara:tutorial:login
```

Place these values under the existing `app.middleware.rate-limit` section.
The unique key prefix avoids counters left by earlier local tests.

Start JAVARA again:

```bash
make run
```

## 2. Send three login requests

Send this request three times from the same terminal:

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"rate-limit-test@example.invalid","password":"Not-A-Real-Password-9!"}'
```

The first two requests should return `401`. The third should return `429 Too
Many Requests` with a `Retry-After` header. Wait for the indicated time before
trying again.

Restore the original login limiter settings after the test, then restart
JAVARA. See the
[authentication protection guide](../guide/authentication-protection.md) for
registration limits, Redis behavior, and suspicious-login controls. If another
authentication workflow returns `429`, see
[rate-limit troubleshooting](../troubleshoot/authentication-rate-limit-429.md)
before retrying.
