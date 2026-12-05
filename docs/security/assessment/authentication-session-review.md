# Authentication and Session Management Review

## Status and scope

This is an evolving repository evidence review for ASVS v5.0.0 chapters V6
(Authentication) and V7 (Session Management). It is not an independent audit,
penetration test, certification, or production-readiness claim.
Run-level evidence IDs, environment/build caveats, and the separation between
automated and manual results are maintained in the
[ASVS evidence ledger](evidence-ledger.md).

- Source baseline: `aacdb7858552fe2cfd35eb40ae04808d0e33c120`, as pinned in
  [assessment scope](scope.md).
- Initial assessment documentation checkout: `0a1c7108a4b5ba74cbb2c99eb36d943464b75381`;
  changes from the source baseline at that point were assessment
  documentation only.
- Review checkpoint date: 2026-11-28. It does not include the subsequent
  2026-11-30 test entry below. Remediation evidence reflects commit `b009b8a`
  and local manual tests, not an independent reassessment.
- Initial baseline: 21 requirements marked `Fail`. Current disposition: 4
  `Fail`, 17 `Pending` retest/evidence, and 324 `Not assessed`.
- No requirement is marked `Pass` or excluded.

The historical findings below are confirmed for the pinned baseline. Current
dispositions account for remediation in the worktree but are not an
independent reassessment or approved exception. The
official requirement text is available in the
[OWASP ASVS v5.0.0 V6 source](https://github.com/OWASP/ASVS/blob/a2ce628f8324a294202c09cff9b0c19f13cf0d68/5.0/en/0x15-V6-Authentication.md)
and [V7 source](https://github.com/OWASP/ASVS/blob/a2ce628f8324a294202c09cff9b0c19f13cf0d68/5.0/en/0x16-V7-Session-Management.md).

## Verification performed

The following focused unit and integration test command completed successfully:

```text
bash scripts/maven.sh -Dtest=AuthControllerTests,AuthServiceTests,AccessTokenServiceTests,SecurityAuthorizationIntegrationTests,CookieSecurityIntegrationTests,ServiceClientCredentialsIntegrationTests,AuthRateLimiterTests,AuthRateLimitInterceptorTests test
```

Result: 32 tests, 0 failures, 0 errors, 0 skipped. Passing tests demonstrate
the behavior they exercise; they do not supply missing controls such as MFA,
password recovery, or access-token revocation.

After subsequent authentication, session, password-policy, and email changes,
the complete Maven test suite also passed: 198 tests, 0 failures, 0 errors,
0 skipped (`bash scripts/maven.sh test`).

For the current AUTH-06 worktree, `make test` passed 225 tests with 0 failures,
0 errors, and 0 skipped. The focused AUTH-06/authentication/email selection
passed another 24 tests after two additional login-lock tests were added. These
are automated results; a partial local manual AUTH-06 retest is recorded below.

On 2026-11-28, after the fresh-install ERD and session-storage changes,
`make test` passed 242 tests with 0 failures, 0 errors, and 0 skipped. This
regression result does not change the ASVS dispositions above; no requirement
is thereby marked `Pass`.

On 2026-11-30, `make test` passed 347 tests with 0 failures and 0 errors. The
invocation SHA and raw output artifact were not retained. Although the source
was later committed as `f79aba1`, the run cannot be tied conclusively to that
commit and remains unpinned evidence in the
[evidence ledger](evidence-ledger.md), not as a requirement-level pass.

### AUTH-06 local retest checklist

Use disposable verified accounts, not accounts needed for ongoing work.
Temporarily lower the failed-authentication thresholds in the ignored
`config/security.yml`, restart the application, and restore the desired
configuration afterward:

1. Set failed-login `threshold: 2`, `window: 5m`, `lock-duration: 1m`, and
   `action: LOCK_AND_NOTIFY`. Submit incorrect passwords from two client
   addresses. Confirm generic failures and the alert; verify the account has
   risk-step-up state, not a hard account lock. A correct password must receive
   an MFA/email step-up challenge, and completing it must issue tokens and
   clear the failed-authentication risk state.
2. Set failed-MFA `threshold: 2` and its action to `LOCK_AND_NOTIFY`.
   Keep `app.security.mfa.max-attempts` above `2` to observe the threshold
   before the individual challenge is consumed. Confirm the alert and that
   failed OTPs do not set or extend the hard account lock. After the challenge
   expires, a correct password must be able to start a fresh step-up challenge.
3. Keep submitting wrong passwords while a risk window is active. Confirm
   further failures do not extend its expiry; verify the risk state expires
   and a successful recovery clears it earlier.
4. Perform a password change and an MFA enrollment/preference change, then
   confirm the configured security-change notification behavior.
5. Verify source-change decision logic with a service unit test: a first source
   and repeated sign-ins from that source should not notify; a different source
   should notify once. Verify actual client-address extraction from different
   networks in staging after configuring a trusted reverse proxy. Do not spoof
   forwarded headers.

Record only outcomes and status codes, not passwords, OTPs, tokens, or raw
network addresses. Keep AUTH-06 `Pending` until these local checks and the
requirement-specific review are completed.

The following 2026-11-27 manual results are historical evidence for the
previous hard-lock behavior and are not the current expected behavior. Retest
using the step-up checklist above before relying on them.

#### Partial local manual retest — 2026-11-27

Two separate verified accounts were tested locally with the configured
threshold of five attempts:

- Five incorrect password logins each returned `401` with the same generic
  `"Invalid email or password"` response. On the fifth attempt, the configured
  temporary lock triggered and the suspicious-sign-in alert email arrived
  with the lock expiry.
- A login on a separate account with email OTP MFA sent the expected
  anti-phishing warning. Five incorrect OTP verifications each returned
  `401` with the generic invalid/expired/used challenge response. On the fifth
  attempt, the configured temporary lock triggered and the MFA security alert
  email arrived with the lock expiry.

During the lock, a correct-password attempt still returned `401` with the
same generic `"Invalid email or password"` response. After waiting 15 minutes,
login succeeded with `200` and access/refresh tokens, confirming sign-in
recovery after the temporary lock.

A local service unit test passed as part of the 8-test
`SuspiciousAuthenticationServiceTests` class. It supplied synthetic source
values in the sequence A, A, B and verified no email-service interaction for
the repeated source and exactly one notification for the changed source. This
verifies decision logic, not HTTP client-address extraction, proxy behavior, or
actual email delivery. Security-change notifications still need local
verification; real source-address and trusted-proxy behavior should be checked
in staging. AUTH-06 remains `Pending`.

Local manual API checks on 2026-11-26, using the local setup and Gmail SMTP,
observed:

- In the registration-verification-login flow, public registration returned
  `201` and the verification email was delivered. Login before verification
  returned `401` with the generic `"Invalid email or password"` response.
  After following the verification link, login returned `200` and issued
  access and refresh tokens. A separate verification-resend request returned
  `202`. Account identifiers and credentials are omitted.
- After verification, a login attempt with an incorrect password returned
  `401` and the same generic `"Invalid email or password"` response.
- A login attempt for an account already marked inactive returned `401` with
  the generic `"Invalid email or password"` response. This confirms inactive
  accounts cannot log in.
- A protected sessions request using a token issued before account
  deactivation was also rejected. The exact HTTP status was not recorded; this
  is evidence of session invalidation after deactivation, distinct from the
  user-deletion check.
- In a single-session password-change check, session listing returned `200`;
  changing the password from that authenticated session returned `200`; and
  a subsequent session-list request using its pre-change access token
  returned `401`. This confirms locally that password change invalidates the
  current access-token session.
- In a separate cross-account check, changing the USER account's password
  returned `200`; that account's pre-change access token then received `401`,
  while the separate ADMIN account could still access its own sessions
  endpoint. This confirms the password change invalidates the changed user's
  session without disrupting an unrelated account.
- A separate password-change test used two active sessions belonging to the
  same USER account; both pre-change sessions were invalidated successfully.
  The precise response status for the second session was not recorded.
- After that change, login with the old password returned `401` with the
  generic `"Invalid email or password"` response, while login with the new
  password returned `200` and issued fresh tokens. This confirms the old
  password was no longer accepted and the new password was active.
- Logging out the session created by that new-password login succeeded; a
  subsequent session-list request using its access token was rejected. This
  further confirms locally that logout invalidates the session. Exact HTTP
  status codes for this check were not provided.
- Separately, refresh returned `200`, and logout returned `200` when given
  the refresh token in the request body.
- In a separate single-session check, `GET /api/v1/auth/sessions` returned
  `200` and listed the active session. Logging out with that session's refresh
  token returned `200`; a subsequent request to the sessions endpoint using
  its previously issued access token returned `401`. This confirms local
  current-session logout invalidates access to protected endpoints. Tokens and
  session identifiers are omitted.
- In a local idle-timeout check, after leaving the admin session inactive for
  more than 15 minutes, `GET /api/v1/auth/sessions` returned `401` and refresh
  returned `401` with `"Refresh token is invalid or expired"`. Since the
  access token also expires after 15 minutes, its `401` alone does not isolate
  idle-timeout behavior; rejection of refresh after the idle period is the
  relevant observation.
- With two sessions active, `GET /api/v1/auth/sessions` returned `200` from
  both sessions and listed both, marking the caller as `current`. Logging out
  one session returned `200`; its access token then received `401`, while the
  other session remained active and was the only session listed. Logging out
  the remaining session also returned `200`, and its access token then
  received `401`. This verifies independent session listing and per-session
  logout locally.
- At the configured concurrent-session limit, an additional login returned
  `409` with `"Maximum number of active sessions reached"`. After logging out
  one session, another login succeeded, and the session list showed five
  active sessions. This verifies the local session cap and slot reuse.
- In a separate two-session check, a request authenticated with one session
  targeted the other session's ID at
  `POST /api/v1/auth/sessions/{sessionId}/terminate`. It returned `200` with
  one session terminated. The caller's token remained valid and listed only
  its own session; the targeted session's access token received `401`. This
  verifies targeted termination of another session locally. Tokens and
  session identifiers are omitted.
- `POST /api/v1/auth/sessions/terminate-all` returned `200` with a response
  indicating four sessions terminated. A subsequent request to list sessions
  with a pre-termination access token returned `401`. This verifies local
  all-session termination, including invalidation of the caller's session.
- In a later repeat, the original access token had expired; refreshing the
  still-active session returned `200`. Calling
  `POST /api/v1/auth/sessions/terminate-all` with the newly issued access
  token and current password then returned `200` with a response indicating
  one session was terminated. A post-termination request using that access
  token has not been recorded.
- Using an administrator account, listing users returned `200`; deleting a
  test user returned `200` and set its deletion timestamp. A protected
  sessions request using that user's pre-deletion access token then returned
  `401`. Account identifiers and email addresses are omitted.
- Using an administrator account, terminating a target user's sessions
  returned `200` with one session terminated. A subsequent protected sessions
  request using the target user's pre-termination access token returned `401`.
  This verifies the local admin-initiated session-termination flow.
- A targeted session-termination attempt later returned `429` (`Too many
  requests`). This is consistent with the configured per-client rate limit;
  a subsequent targeted termination succeeded as described above.
- In a self-service email-change check, the request returned `202` and the
  confirmation email was delivered. Its link was described as single-use and
  expiring after 24 hours. The existing session remained active before
  confirmation. Confirmation returned `200`; afterward, the pre-change access
  token received `401`, login with the old email returned the generic `401`,
  and login with the new email returned `200` with fresh tokens. This confirms
  the local email-change, confirmation, and session-revocation flow. Email
  addresses and the confirmation link are omitted.
- A new-session notification email was received during local login testing.
- The password-change security notification email was also received locally.
- On 2026-11-27, `EMAIL_OTP` was enrolled from an authenticated session.
  The enrollment email was received with a five-minute code, and verification
  returned `200` with Email OTP enabled and preferred. As designed, enrollment
  revoked the active sessions: a subsequent sessions request with the old
  access token returned `401`. A new login selecting `EMAIL_OTP` returned
  `202` with a challenge and sent another code. OTP verification succeeded and
  returned access/refresh tokens; `GET /api/v1/auth/sessions` with the new
  access token returned `200` and listed the new session as current. OTP values,
  tokens, challenge IDs, session IDs, and recipient addresses are omitted.
  Replaying the same OTP verification after successful completion returned
  `401` with the generic `"MFA challenge is invalid, expired, or has already
  been used"` response, confirming that the challenge cannot be reused.
  A security-awareness sentence telling recipients never to share the code,
  including with anyone claiming to be support, was added afterward and is
  covered by a focused notification unit test. On a subsequent local check,
  the OTP email was received with this updated warning and the configured
  “Powered by Javara Starter” attribution. The OTP value is omitted.
- After that MFA login, logout succeeded. A subsequent
  `GET /api/v1/auth/sessions` using the same access token returned `401`,
  confirming locally that logout invalidated this MFA-created session.
- In a public-registration retest, a new address received the generic `202`
  response and verification email. Login before verification returned the
  generic `401`; following the verification link returned `200`, and reusing
  the consumed link returned `400`. After verification, login requesting
  `EMAIL_OTP` on an account without an enrolled factor returned `400`;
  ordinary login succeeded. Submitting registration again for the same
  verified address returned the same generic `202` response and did not send
  another verification email. This confirms the duplicate-registration
  response does not claim that a new account was created; response-equivalence
  is also covered by an integration test. Tokens, links, addresses, and
  credentials are omitted.
- In a local SMTP-failure simulation using an unavailable loopback endpoint,
  login still succeeded and the listener logged the `NEW_SESSION` event type
  and `MailSendException` class without logging the message contents. This
  verifies local failure handling and sanitized logging, not automatic retry;
  no durable outbox or retry mechanism is implemented.
- Initial SMTP authentication attempts failed. Delivery succeeded after the
  local SMTP credentials were corrected. This is not staging evidence; delivery
  is confirmed for local tests; retry behavior and production operational
  handling remain unverified.
- In an emergency password-reset and recovery check, the administrator's reset
  request returned `202`; the security notice was delivered to the account's
  verified address. A protected sessions request using the pre-reset
  session returned `401`, and login with the pre-reset password returned
  `401` with the generic `"Invalid email or password"` response.
- The administrator then authorized recovery. The request returned `202`, and
  a single-use recovery link with a one-hour expiry was delivered. The
  previously invalidated password was rejected with an explanatory message;
  the recovery form remained available for another attempt. A different
  password was set successfully. Login with the pre-reset password still
  returned `401`, while login with the newly set password succeeded. Passwords,
  tokens, account identifiers, and recipient addresses are omitted.

### Fresh-install local retest (2026-11-28, `SINGLE` tenancy)

After creating a fresh PostgreSQL database and starting JAVARA with tenancy
mode `SINGLE` and the configured authentication modules enabled, the following
results were observed:

- Bootstrap ADMIN login succeeded and a new-session notification email was
  received.
- Public registration returned the generic `202` response and delivered a
  verification email. Login before verification returned `401` with the
  generic `"Invalid email or password"` response.
- Opening the verification link displayed the confirmation page; submitting
  the confirmation returned `200`. Login after verification returned `200`
  with the `USER` role.
- `GET /api/v1/auth/sessions` returned `200` for both ADMIN and USER sessions,
  each identifying its current session.
- After more than 15 minutes without activity, the USER's session-list request
  and refresh request both returned `401`. The session-list result is also
  expected because the access token itself expires after 15 minutes; the
  refresh rejection confirms that the idle-session policy prevented renewal.
  The configured refresh-token TTL is an upper bound and does not extend a
  session past its idle or absolute expiry.
- `GET /api/v1/users` returned `200` for the ADMIN session and `403` for the
  USER session, matching the endpoint's `users:read` authorization.
- ADMIN logout returned `200`; a subsequent protected user-list request using
  the logged-out access token returned `401`, confirming access was rejected
  after logout.

Verification links, tokens, session identifiers, account identifiers, email
addresses, and credentials are omitted. These results cover only the recorded
single-tenant local flows; they do not assess shared multi-tenant mode or
complete the requirement-specific ASVS review. Existing ASVS dispositions
remain unchanged.

### Idle-timeout-disabled local retest (2026-11-28, `SINGLE` tenancy)

The local configuration used `idle-timeout-enabled: false`,
`idle-timeout: 15m`, `absolute-lifetime: 12h`, and
`max-concurrent-sessions: 5`, set through `make security-setup`. The recorded
results show that `make test` passed and `make run` started successfully.
After a fresh USER login and more than 15 minutes without requests:

- `GET /api/v1/auth/sessions` with the original access token returned `401`
  (`Authentication is required`). This is expected because the access token
  itself expires after 15 minutes; it does not by itself show that the
  server-side session expired.
- Refresh with the current refresh token succeeded and returned new tokens.
  Using the new access token, the same session-list request returned `200` and
  showed the current session with recent activity.

This local smoke-test result is consistent with the intended behavior:
disabling idle expiry allows a session to continue past the idle interval
when refreshed, while the separate access-token lifetime still applies. The
test did not reach the 12-hour maximum session duration or the refresh-token
TTL, so it does not verify those expiry boundaries. Tokens, session
identifiers, account identifiers, email addresses, and credentials are
omitted. This remains local smoke-test evidence; ASVS dispositions are
unchanged.

### Refresh rotation and logout local retest (2026-11-28, `SINGLE` tenancy)

During a USER session refresh check, the response contained a different access
token and refresh token. Logout with the original login refresh token and then
logout with the newly issued refresh token each returned `200`. Afterwards,
protected session-list requests using either access token returned `401`.
The observed final state is consistent: refresh creates new tokens for the
same session, and logout with the current token revokes that session, making
both access tokens unusable. The first logout used an already-rotated token;
the manual sequence does not independently establish whether that call alone
ended the session.

The implementation now also revokes the associated session when logout is
called with a stored, already-rotated refresh token. A focused integration test
verifies that both the pre-refresh and post-refresh access tokens then receive
`401`. Token values are intentionally omitted and must not be reused. This
local observation does not change any ASVS disposition.

Refresh-token rotation is now enabled by default and can be disabled through
`make security-setup`. With rotation disabled, refresh keeps the same token;
the token's expiry remains fixed from login and replay detection is unavailable.
The deployment default remains the security-oriented behavior, but the setting
is configurable to fit different client and risk requirements. This
configuration choice does not by itself establish ASVS compliance or change
any assessment disposition.

### Refresh rotation enabled local retest (2026-11-28)

In a subsequent local test, refresh-token rotation was expected to be
disabled, but the recorded wizard input selected `true`, and the saved
`config/security.yml` also contained `refresh-token-rotation-enabled: true`.
The refresh response returned a different refresh token, which is the expected
behavior with rotation enabled; this does not indicate an implementation
failure. Only the enabled path is verified, not the disabled path.
Token values are intentionally omitted and must not be reused. No ASVS
disposition is changed by this observation.

### Email MFA enrollment and login local retest (2026-11-28)

During local email MFA enrollment, an `ENROLL` challenge returned the generic
`401` after one incorrect code, then succeeded when the valid code was
submitted to the enrollment verification endpoint. The old access token
then received `401`, consistent with successful MFA enrollment revoking
existing sessions. A subsequent password login without an explicit
`mfaMethod` returned a `202` challenge (`VERIFY`) using the preferred
`EMAIL_OTP` factor; this is an intermediate MFA step, not a completed login.
One incorrect OTP returned `401`, and the valid code for that same still-valid
challenge then completed login and issued tokens. A protected session-list
request using the resulting access token returned `200`.

The saved local configuration had idle timeout disabled, maximum session
duration enabled at 12 hours, refresh-token rotation enabled, and five
concurrent sessions. The recorded session expiry was 12 hours after its
start, consistent with the fixed maximum duration; disabling idle expiry does
not remove that limit. The configured failed-MFA policy is five attempts
within 10 minutes with `LOCK_AND_NOTIFY`; one wrong code is below that
threshold. These observations are consistent with the configured flow, but
are local smoke-test evidence only. They do not establish ASVS Level 3
compliance or change any assessment disposition. Challenge IDs, codes, tokens,
and account identifiers are intentionally omitted.

These are local smoke-test observations, not requirement-by-requirement ASVS
verification. Tokens, passwords, and recipient addresses are deliberately
excluded. No production or staging environment was assessed.

Evidence references for the committed remediation include:

- Authentication and password change: [`AuthController`](../../../src/main/java/com/elsyah/tech/javara/controller/auth/AuthController.java),
  [`AuthService`](../../../src/main/java/com/elsyah/tech/javara/service/auth/AuthService.java),
  [`UserService`](../../../src/main/java/com/elsyah/tech/javara/service/user/UserService.java),
  [`AuthControllerTests`](../../../src/test/java/com/elsyah/tech/javara/unit/auth/controller/AuthControllerTests.java),
  and [`UserServiceTests`](../../../src/test/java/com/elsyah/tech/javara/unit/user/service/UserServiceTests.java).
- Session lifecycle: [`SessionManagementService`](../../../src/main/java/com/elsyah/tech/javara/service/auth/SessionManagementService.java),
  [`SessionTokenValidator`](../../../src/main/java/com/elsyah/tech/javara/service/auth/SessionTokenValidator.java),
  [`SessionTokenValidatorTests`](../../../src/test/java/com/elsyah/tech/javara/unit/auth/service/SessionTokenValidatorTests.java),
  and [`UserConcurrentIntegrationTests`](../../../src/test/java/com/elsyah/tech/javara/integration/UserConcurrentIntegrationTests.java).
- Password datasets: [`PasswordPolicyService`](../../../src/main/java/com/elsyah/tech/javara/service/user/PasswordPolicyService.java),
  [`PasswordPolicyConfigurationTests`](../../../src/test/java/com/elsyah/tech/javara/unit/middleware/security/PasswordPolicyConfigurationTests.java),
  and [`BootstrapAdminServiceTests`](../../../src/test/java/com/elsyah/tech/javara/unit/user/service/BootstrapAdminServiceTests.java).
- Email verification and notices: [`EmailVerificationService`](../../../src/main/java/com/elsyah/tech/javara/service/email/EmailVerificationService.java),
  [`EmailMessageListener`](../../../src/main/java/com/elsyah/tech/javara/service/email/EmailMessageListener.java),
  [`EmailVerificationIntegrationTests`](../../../src/test/java/com/elsyah/tech/javara/integration/EmailVerificationIntegrationTests.java),
  and [`EmailNotificationServiceTests`](../../../src/test/java/com/elsyah/tech/javara/unit/email/service/EmailNotificationServiceTests.java).
- Emergency password reset and recovery: [`AdminPasswordResetController`](../../../src/main/java/com/elsyah/tech/javara/controller/user/AdminPasswordResetController.java),
  [`PasswordResetService`](../../../src/main/java/com/elsyah/tech/javara/service/auth/PasswordResetService.java),
  [`EmailVerificationIntegrationTests`](../../../src/test/java/com/elsyah/tech/javara/integration/EmailVerificationIntegrationTests.java),
  and migration [`V6__track_compromised_password_hashes.sql`](../../../src/main/resources/db/migration/V6__track_compromised_password_hashes.sql).

The review also inspected the password request/hash path, authentication and
user controllers, token lifecycle, JWT validation, and the production/API
guides. No production or staging environment was available or assessed.

## Remediation in commit `b009b8a`

The assessment baseline above is historical. The following remediation is
included in commit `b009b8a` and has not yet been independently re-assessed.
The original matrix findings remain baseline findings; no requirement is being
claimed as `Pass`.

- User access tokens now carry a session identifier and are checked against
  active session state on protected requests. Logout, password changes, account
  disablement/deletion, and explicit session termination revoke access through
  that server-side check.
- Refresh-token records now preserve session start and last-activity times.
  Defaults are 15 minutes idle, 12 hours absolute, and five concurrent sessions;
  another login is rejected at the limit. The current policy is global, not
  tenant-specific.
- Users can list and terminate their sessions; administrators can terminate a
  target user's sessions. These termination actions require the acting user's
  current password and are rate-limited to five requests per 15 minutes per
  client address by default.
- The API guide documents these defaults, endpoint behavior, migration impact,
  and deployment caveats.
- Self-service password change now uses
  `POST /api/v1/auth/password/change`, requires an authenticated USER/ADMIN and
  the current password, rejects reuse, rate-limits attempts, and revokes all
  sessions. The legacy user-update DTO no longer accepts a password. Cookie
  mode clears its authentication cookies after success.
- Password creation, self-service changes, and bootstrap-admin creation now
  check an operator-managed denylist and local compromised-password hashes.
  Startup fails with actionable messages if required files are missing,
  unreadable, undersized, empty, or malformed. Production/staging profiles
  cannot disable the policy, and illustrative sample mode is limited to
  local/development/test profiles. Setup seeds tiny example files so local
  startup works, but no production-quality dataset is bundled or independently
  verified; data provenance, licensing, freshness, coverage, and deployment
  remain operational evidence still required for assessment.
- Public registration now creates an unverified USER and issues a single-use,
  expiring email-verification token. Login rejects unverified accounts with a
  generic invalid-credentials response; existing and bootstrap accounts remain
  verified. Resend uses a generic `202` response.
- Self-service email changes require the current password and verification of
  the new address; the existing address remains active until confirmation.
  Completing an email change revokes the user's active sessions. The legacy
  user-update endpoint cannot change email or password; the admin email-change
  route requires the administrator's current password.
- SMTP delivery and security-notification events are implemented for
  verification, password changes, email changes, new sessions, user-requested
  password recovery, and emergency password-reset notices. Delivery
  occurs after commit and   SMTP exceptions are logged without message contents.
  There is no durable outbox or automatic retry, so successful delivery and
  operational handling remain incomplete evidence.

The focused regression command completed successfully with 48 tests,
0 failures, and 0 errors:

```text
bash scripts/maven.sh -Dtest=PasswordPolicyServiceTests,PasswordPolicyConfigurationTests,UserServiceTests,BootstrapAdminServiceTests,SecurityAuthorizationIntegrationTests test
```

This verifies only the tested repository behavior. Database-write cost on every
authenticated user request has not been load-tested. Token/timeout behavior
and session-termination edge cases still need requirement-specific retesting.
The configured password-data files are illustrative samples, not approved
production datasets; provenance, licensing, freshness, coverage, and
large-corpus performance remain open. Password-change email delivery has been
confirmed locally, but there is no durable outbox.
Context-specific password-word checks, production-verified phishing-resistant
MFA, sensitive-operation step-up, and suspicious-authentication detection
remain open. Public registration now uses a generic response to reduce
account-enumeration risk; local retesting remains pending. User-initiated
password recovery and administrator emergency randomization are implemented.
Emergency randomization invalidates the
credential, revokes sessions, locks sign-in, and sends an administrator-authored
notice; after out-of-band support verification, the user receives a one-time
link and chooses a new password. Automated integration coverage exists; local
SMTP-failure recovery and requirement-specific ASVS review remain pending.

## Initial baseline findings and current disposition

The evidence and gap descriptions in this table describe the pinned initial
baseline. `Pending` means remediation is present or partially evidenced in
commit `b009b8a`, but the complete ASVS requirement has not been verified.
Only `Pass` can indicate a verified requirement; none is claimed here.

### V6 - Authentication

| Finding | Requirement | Baseline evidence and gap | Current disposition |
|---|---|---|---|
| <a id="auth-01"></a>AUTH-01 | V6.1.2, V6.2.11 | No context-specific password-word list is documented or enforced. The password request validates presence, length, and email format; the password service only encodes and verifies hashes. See [`UserRequest`](../../../src/main/java/com/elsyah/tech/javara/request/user/UserRequest.java), [`PasswordHashService`](../../../src/main/java/com/elsyah/tech/javara/utils/security/PasswordHashService.java). | `Fail` — common/breached-password checks do not provide a customer/JAVARA context-word policy. |
| <a id="auth-02"></a>AUTH-02 | V6.2.3 | The baseline self-service `PUT /api/v1/users/{id}` accepted a password without current-password re-authentication. | `Pending` — dedicated authenticated password-change endpoint requires the current password and revokes sessions; regression tests and local change were successful. Retest against the complete requirement. |
| <a id="auth-03"></a>AUTH-03 | V6.2.4 | The baseline had no disallowed-password dataset check. | `Pending` — policy is applied at registration, password change, and bootstrap; production requires at least 3,000 entries. Only illustrative local data is present, so approved dataset evidence is outstanding. |
| <a id="auth-04"></a>AUTH-04 | V6.2.12 | The baseline had no breached-password check in password creation or update. | `Pending` — offline hash lookup is implemented and tested; the sample hash file is not a production breach corpus. Source, license, coverage, freshness, and production deployment evidence are outstanding. |
| <a id="auth-05"></a>AUTH-05 | V6.3.3 | The initial production guide listed multi-factor authentication as unavailable. Level 3 requires a phishing-resistant hardware-based factor unless an accepted rationale and comprehensive mitigations apply. See [production boundaries](../../guide/production-and-adoption.md). | `Fail` — the `PHISHING_RESISTANT` profile now requires WebAuthn-only MFA and user verification. Supplementary local browser evidence ([`MAN-E010`](evidence-ledger.md), [`OPS-MAN-016`](../../assessments/functional-operational-manual-evidence.md#ops-man-016)/[`OPS-MAN-017`](../../assessments/functional-operational-manual-evidence.md#ops-man-017)) confirms ordinary passkey login, required enrollment, and subsequent `VERIFY` login, but does not attest hardware properties or establish approved production authenticators, every authentication path, or recovery. |
| <a id="auth-06"></a>AUTH-06 | V6.3.5 | No mechanism was found to detect and notify users of suspicious successful or unsuccessful authentication attempts. | `Pending` — deployment-configurable detectors cover repeated failed password/MFA checks, a changed successful network source, and security-setting changes. Failed-authentication thresholds now trigger a bounded risk window and MFA/email step-up instead of an unauthenticated hard account lock; verified step-up or password recovery clears that state. [`OPS-AUTO-013`](../../assessments/functional-operational-automated-evidence.md#ops-auto-013) verifies wrong bootstrap-password denial and absence of session issuance in integration tests. [`OPS-MAN-024`](../../assessments/functional-operational-manual-evidence.md#ops-man-024) records a local `401`, but its account-scoped session check is unconfirmed. These cases do not establish suspicious-attempt detection or notification. Automated and local retests, source-change/security-change paths, trusted-proxy review, and the complete requirement-specific assessment remain. |
| <a id="auth-07"></a>AUTH-07 | V6.3.7 | The baseline had no notification flow for authentication-detail changes. | `Pending` — verification, email-change, new-session, and password-change messages were received locally; emergency-reset and recovery email paths have automated coverage. An SMTP failure was caught and logged without message contents. Durable retry/outbox and production operational evidence remain outstanding. |
| <a id="auth-08"></a>AUTH-08 | V6.3.8 | Login uses a generic invalid-credentials message, but duplicate public registration returned HTTP 409 and `"Email already exists"`. | `Pending` — public registration now returns the same generic `202` response for new and existing addresses, including database uniqueness races. Automated response-equivalence checks and local retest passed; complete requirement-specific review, including timing considerations, remains. |
| <a id="auth-09"></a>AUTH-09 | V6.4.3 | Users can request password recovery through a generic-response endpoint; reset tokens go only to the verified email address and users choose their own new password. | `Pending` — hashed single-use tokens, expiry, password policy enforcement, and session revocation are implemented. Local recovery succeeded with a new password; the previously invalidated password was rejected without consuming the recovery link. Requirement-specific recovery review remains. |
| <a id="auth-10"></a>AUTH-10 | V6.4.6 | Administrators can trigger emergency credential randomization but cannot see or choose the generated credential. The action revokes sessions and blocks login until support verifies the user and authorizes user-controlled recovery. | `Pending` — automated tests and local manual checks cover emergency randomization, notice delivery, rejection of the pre-reset session and password, administrator-authorized recovery, rejection of the invalidated password, and successful user-set recovery. SMTP-failure recovery and requirement-specific review remain. |
| <a id="auth-11"></a>AUTH-11 | V6.3.6 | Email must not be used as a single-factor or multi-factor authentication mechanism at Level 3. | `Pending` — `STANDARD` supports Email OTP, while `PHISHING_RESISTANT` rejects email factors and risk-step-up fallback and publishes `MfaRecoveryRequiredEvent` when no enrolled WebAuthn factor is available. Production recovery integrations and all authentication paths remain unverified. |

### V7 - Session Management

| Finding | Requirement | Baseline evidence and gap | Current disposition |
|---|---|---|---|
| <a id="ses-01"></a>SES-01 | V7.1.1 | The baseline did not document inactivity and maximum session duration or the associated risk rationale. | `Pending` — local checks confirmed refresh rejection after more than 15 minutes when idle expiry was enabled, and successful refresh beyond 15 minutes when it was disabled; the protected request still returned `401` because the access token had expired. Automated tests cover the secure 12-hour maximum session duration and the fixed-from-login refresh-token TTL fallback when the `absolute-lifetime-enabled` setting is disabled. Local manual verification of the maximum-session-duration setting remains outstanding, as do risk rationale and the complete requirement-specific timeout/re-authentication assessment. |
| <a id="ses-02"></a>SES-02 | V7.1.2 | The baseline did not document or enforce a concurrent-session limit. | `Pending` — local testing confirmed the configured cap rejects an additional login with `409` and allows another login after a slot is freed. Requirement-specific edge cases and risk rationale remain outstanding. |
| <a id="ses-03"></a>SES-03 | V7.3.2 | The baseline refresh flow could extend sessions without preserving an absolute start time. | `Pending` — `AuthServiceTests.repeatedRefreshesPreserveAbsoluteExpiryAndRejectAtBoundary` verifies six refresh rotations near the end of a 12-hour session preserve the same absolute expiry, then rejects and revokes the session at the exact expiry boundary. Requirement-specific review remains. |
| <a id="ses-04"></a>SES-04 | V7.4.1 | The baseline revoked refresh tokens but left already-issued access JWTs usable until expiry. | `Pending` — local two-session logout, targeted termination, and all-session termination confirmed revoked access tokens receive `401`. Other revocation causes and the full requirement still need verification. |
| <a id="ses-05"></a>SES-05 | V7.4.2 | The baseline did not revoke all access/session state on user disablement or deletion. | `Pending` — local user deletion invalidated a pre-existing access token (`401`); a separate deactivation check also rejected a token issued before deactivation, but its status was not recorded. Full requirement-specific verification remains outstanding. |
| <a id="ses-06"></a>SES-06 | V7.4.3 | The baseline password-change flow did not end already-issued access-token sessions. | `Pending` — local tests confirmed password change invalidates the changed user's session, including two sessions belonging to the same USER; an unrelated ADMIN session remained active. Full requirement-specific review remains outstanding. |
| <a id="ses-07"></a>SES-07 | V7.4.5 | The baseline had no administrator endpoint to terminate another user's sessions. | `Pending` — local admin-initiated termination returned `200` for one session, and the target's pre-termination access token then received `401`. Audit-trail and complete requirement-specific review remain outstanding. |
| <a id="ses-08"></a>SES-08 | V7.5.1 | The baseline allowed email updates without re-authentication or new-address verification. | `Pending` — self-service email change requires the current password and confirmation of the new address; local confirmation and login with the new address succeeded. |
| <a id="ses-09"></a>SES-09 | V7.5.2 | The baseline had no user session listing or individual/all-session termination endpoints. | `Pending` — listing, current-session logout, targeted termination of another session, and all-session termination were verified locally. The complete ASVS requirement still needs review. |
| <a id="ses-10"></a>SES-10 | V7.5.3 | Sensitive changes lacked a verified step-up or secondary factor. | `Fail` — MFA is enforced only in the login flow; sensitive operations do not yet require step-up verification. |

## Remaining work

These dispositions cover only the 21 requirements identified during the
initial V6/V7 review. The current matrix has 4 `Fail`, 17 `Pending`, and 324
`Not assessed`; no requirement is `Pass`. Other V6/V7 requirements and every
other ASVS chapter still require assessment. Deployed rate limits, notification
delivery, operational controls, performance, and customer/production evidence
need separate requirement-specific verification.

Recommended next steps are:

1. Complete requirement-specific review of the session controls and record the
   timeout and re-authentication risk rationale. Current-session logout,
   targeted termination, all-session termination, concurrent-session cap
   behavior, idle refresh rejection, deletion revocation, token rejection after
   account disablement, and the repeated-refresh absolute-expiry boundary were
   verified locally or with focused automated tests.
2. Assess whether durable outbox/retry is required before relying on notices,
   and gather SMTP delivery/alerting evidence in staging. Local SMTP failure
   logging and delivery of verification, email-change, new-session, and
   password-change notifications were verified.
3. Select and supply approved password datasets with documented provenance,
   license, freshness, coverage, and production deployment evidence.
4. Address the confirmed gaps: context-specific password words, production
   verification and enforcement of phishing-resistant MFA, sensitive-operation
   step-up. Locally test suspicious-authentication detection and generic
   registration responses, user-initiated recovery, emergency randomization,
   support authorization, and recovery after SMTP failure.
5. Continue requirement-by-requirement V6/V7 review, then assess all remaining
   ASVS chapters and the multi-tenant and deployment/operations workstreams.

## Current documentation pointers

Added 2026-12-02 as navigation only; these links do not update the pinned
assessment baseline, findings, or requirement dispositions:

- Current feature/source/test mapping:
  [Feature Catalog](../../FEATURE-CATALOG.md).
- Current authentication and protection guidance:
  [Authentication protection](../../guide/authentication-protection.md),
  [JWT and sessions](../../guide/jwt-and-sessions.md), and
  [MFA](../../guide/mfa.md).
- Run-level evidence provenance:
  [ASVS evidence ledger](evidence-ledger.md).
