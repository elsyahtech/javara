# Authentication endpoint returns `429 Too Many Requests`

## Symptoms

A `POST` request to an authentication endpoint returns `429` with
`Too many requests. Try again later.` The response may occur before the
endpoint's normal response or email behavior.

## Cause

When authentication rate limiting is enabled, JAVARA checks the request in an
interceptor before calling the controller. By default,
`POST /api/v1/auth/register`, `POST /api/v1/auth/email/verification/resend`,
and `POST /api/v1/auth/email/verify` share the `register` rate-limit settings:
five requests per hour, keyed by the resolved client IP. Requests from the
same local machine therefore use the same bucket.

The `429` response includes a `Retry-After` header with the remaining wait in
seconds. The counter is stored in Redis, so restarting only the JAVARA process
does not clear it. A `429` means the request was rejected before the
verification handler ran; it does not mean the verification token was invalid
or consumed.

There is a separate per-email notification cooldown. That cooldown suppresses
additional email while the endpoint can still return its generic `202`
response; it is different from the IP-based `429` limit. A verified account
does not need another verification email.

## Resolution

1. Stop retrying the affected routes from the same client IP.
2. Inspect the `Retry-After` response header from the existing `429` response.
   Wait at least that many seconds, then make one controlled request.
3. If the header was not retained, wait for the full configured rate-limit
   window without sending more requests to those routes. The packaged default
   for this group is one hour.
4. If a request still returns `429` after the indicated wait, check that no
   other local client or process is using the same IP bucket and confirm the
   effective `app.middleware.rate-limit.register` settings.
5. Do not flush Redis or delete rate-limit keys to recover. If Redis is
   unavailable, the expected response is `503`, not `429`; investigate Redis
   connectivity separately.

## Continuing a disposable local test

If the default window would interrupt unrelated local testing, use a
disposable local configuration with a test-only `key-prefix` and, if needed,
adjust `max-requests` or `window` under
`app.middleware.rate-limit.register`. Restart JAVARA after changing
configuration. A different prefix creates a separate rate-limit bucket; it
does not test the packaged default. Record the altered profile with the test
result, restore the intended settings afterward, and never disable or weaken
limits in a shared or production environment to bypass a `429`.

For the canonical settings and limit behavior, see
[Authentication protection](../guide/authentication-protection.md). For a
controlled local limit exercise, see the
[rate-limit tutorial](../tutorial/rate-limits.md).
