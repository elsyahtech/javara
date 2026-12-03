# Tutorial: Browser Authentication with Cookies

## What you will do

Build a small browser page that signs in to a local JAVARA server using
HttpOnly cookies. The page will get a CSRF token, sign in, call a protected
endpoint, refresh the session, and log out. You do not need an existing
frontend application.

An HttpOnly cookie is a browser-managed value that JavaScript cannot read.
JAVARA uses it to send access and refresh tokens without putting those token
values in the page. A CSRF token is a separate value used to protect
state-changing requests such as login, refresh, and logout.

**Difficulty:** Advanced | **Time:** About 45-60 minutes, prerequisites ready
**Additional requirements:** Node.js/npm, a browser, working email delivery,
and access to the test account's inbox.

## Before you start

- Have a local JAVARA installation that you can edit and restart. This
  tutorial uses the API address `http://localhost:8080`.
- Complete the [first API tutorial](first-api-workflow.md) using
  `BEARER` transport. Create a verified USER account and enroll email OTP
  with the [email OTP tutorial](mfa-email-otp.md). This prepares the account
  before you switch JAVARA to cookie transport below.
- Know that USER's password and be able to open its email inbox.
- Have Node.js and npm installed. In a terminal, run `node --version` and
  `npm --version`. If either command is not found, install the current
  Node.js LTS version from [nodejs.org](https://nodejs.org/) and open a new
  terminal.
- Use this HTTP setup only on your own computer for local testing. Do not
  use `cookie-secure: false` on a public or production server.

## 1. Configure JAVARA for local cookie testing

Open `config/application.yml` in the JAVARA repository. Add or merge these
values under the existing `app:` section. Do not add a second `app:` key.
Keep unrelated settings that are already there.

```yaml
app:
  security:
    jwt:
      transport: COOKIE
      cookie-secure: false
      cookie-same-site: Strict
  web:
    cors:
      enabled: true
      allowed-origins:
        - http://localhost:3000
      allowed-headers:
        - Authorization
        - Content-Type
        - X-XSRF-TOKEN
      allow-credentials: true
```

The page you create will be served from exactly `http://localhost:3000`, so
JAVARA must allow that exact origin. Do not use `*` when credentials are
enabled. The `X-XSRF-TOKEN` header must be allowed so the browser can send
the CSRF token.

The `cookie-secure: false` setting is only for this local HTTP exercise.
Production cookies must use HTTPS and `cookie-secure: true`.

Restart JAVARA using your normal local start command. If following the
first API tutorial, run `make run` from the JAVARA repository root and leave
that terminal open.

## 2. Create a small browser application

Open a second terminal. Create a separate folder for the browser page and
move into it:

```bash
mkdir javara-cookie-client
cd javara-cookie-client
npm init -y
npm install --save-dev vite
npm pkg set type=module
npm pkg set 'scripts.dev=vite --host localhost --port 3000'
mkdir -p src
```

If you already have a browser folder, open that folder instead and do not
run `mkdir` or `npm init -y` again. The other commands install Vite and add
the local `npm run dev` command.

In VS Code, open the `javara-cookie-client` folder. Create `index.html` in
that folder and paste in this page:

```html
<!doctype html>
<html lang="en">
  <head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>JAVARA cookie test</title>
  </head>
  <body>
    <main>
      <h1>JAVARA cookie sign-in test</h1>
      <p>Use this page only with your local JAVARA server.</p>

      <label>
        Account email
        <input id="email" type="email" autocomplete="username">
      </label>
      <br>
      <label>
        Account password
        <input id="password" type="password" autocomplete="current-password">
      </label>
      <br>
      <label>
        Email sign-in code, if requested
        <input id="otp-code" inputmode="numeric" autocomplete="one-time-code">
      </label>
      <br>
      <button id="csrf" type="button">Check CSRF setup</button>
      <button id="login" type="button">Sign in</button>
      <button id="verify-otp" type="button">Confirm email code</button>
      <button id="protected" type="button">Check signed-in account</button>
      <button id="refresh" type="button">Refresh session</button>
      <button id="logout" type="button">Sign out</button>
      <pre id="status">Ready</pre>
    </main>
    <script type="module" src="/src/main.js"></script>
  </body>
</html>
```

Create `src/main.js` and paste in this code:

```javascript
const apiOrigin = "http://localhost:8080";
const status = document.querySelector("#status");
let otpChallengeId = null;

function field(id) {
  return document.querySelector(`#${id}`).value;
}

async function readResponse(response) {
  const text = await response.text();
  const result = text ? JSON.parse(text) : {};

  if (!response.ok) {
    throw new Error(
      result.error || result.message || `Request failed with HTTP ${response.status}`
    );
  }

  return { result, statusCode: response.status };
}

async function getCsrfToken() {
  const response = await fetch(`${apiOrigin}/api/v1/auth/csrf`, {
    credentials: "include"
  });
  const { result } = await readResponse(response);

  if (!result.data?.token || !result.data?.headerName) {
    throw new Error("JAVARA did not return a CSRF token and header name.");
  }
  return result.data;
}

async function request(path, { method = "GET", body } = {}) {
  const headers = {};
  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  if (method !== "GET") {
    const csrf = await getCsrfToken();
    headers[csrf.headerName] = csrf.token;
  }

  const response = await fetch(`${apiOrigin}${path}`, {
    method,
    headers,
    credentials: "include",
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  });

  return readResponse(response);
}

async function run(buttonId, action) {
  const button = document.querySelector(`#${buttonId}`);
  button.disabled = true;
  status.textContent = "Working...";

  try {
    await action();
  } catch (error) {
    status.textContent = error instanceof Error ? error.message : "Request failed";
  } finally {
    button.disabled = false;
  }
}

async function checkCsrf() {
  await getCsrfToken();
  status.textContent =
    "CSRF setup works. JAVARA returned a token and the browser was allowed to receive its cookie.";
}

async function signIn() {
  const { result, statusCode } = await request("/api/v1/auth/login", {
    method: "POST",
    body: {
      email: field("email").trim(),
      password: field("password"),
      mfaMethod: "EMAIL_OTP"
    }
  });

  if (statusCode === 202) {
    const challenge = result.data?.mfaChallenge;
    if (!challenge || challenge.method !== "EMAIL_OTP") {
      throw new Error(
        "This example can complete email OTP only. The login response did not contain an EMAIL_OTP challenge."
      );
    }
    otpChallengeId = challenge.challengeId;
    status.textContent =
      "JAVARA sent an email code. Enter it above, then click Confirm email code.";
    return;
  }

  status.textContent =
    result.message || "Sign-in succeeded. Click Check signed-in account.";
}

async function confirmEmailCode() {
  if (!otpChallengeId) {
    throw new Error("First click Sign in and wait for the email code.");
  }

  const { result } = await request("/api/v1/auth/mfa/login/otp/verify", {
    method: "POST",
    body: {
      challengeId: otpChallengeId,
      code: field("otp-code").trim()
    }
  });

  otpChallengeId = null;
  document.querySelector("#otp-code").value = "";
  status.textContent =
    result.message || "Email verification succeeded. Click Check signed-in account.";
}

async function checkSignedInAccount() {
  const { result } = await request("/api/v1/auth/mfa");
  status.textContent = JSON.stringify(result.data, null, 2);
}

async function refreshSession() {
  const { result } = await request("/api/v1/auth/refresh", {
    method: "POST",
    body: {}
  });
  status.textContent =
    result.message || "Session refreshed. Click Check signed-in account to confirm.";
}

async function signOut() {
  const { result } = await request("/api/v1/auth/logout", {
    method: "POST",
    body: {}
  });
  otpChallengeId = null;
  status.textContent =
    result.message || "Signed out. Click Check signed-in account to confirm access was removed.";
}

document.querySelector("#csrf").addEventListener("click", () => {
  run("csrf", checkCsrf);
});
document.querySelector("#login").addEventListener("click", () => {
  run("login", signIn);
});
document.querySelector("#verify-otp").addEventListener("click", () => {
  run("verify-otp", confirmEmailCode);
});
document.querySelector("#protected").addEventListener("click", () => {
  run("protected", checkSignedInAccount);
});
document.querySelector("#refresh").addEventListener("click", () => {
  run("refresh", refreshSession);
});
document.querySelector("#logout").addEventListener("click", () => {
  run("logout", signOut);
});
```

The code uses `credentials: "include"` so the browser sends cookies to
JAVARA. It reads the CSRF token from the `/csrf` response, then sends it in
the header name JAVARA returned. It never reads or prints the HttpOnly access
or refresh cookies.

## 3. Start the page and check CSRF

In the browser-client terminal, start Vite:

```bash
npm run dev
```

Vite prints a local address. Open `http://localhost:3000` in your browser.
Click **Check CSRF setup**. The page should say that JAVARA returned a CSRF
token and the browser received its cookie.

If the check fails, make sure JAVARA is running with `transport: COOKIE`,
the CORS origin is exactly `http://localhost:3000`, and
`allow-credentials: true`.

## 4. Sign in

Enter the USER account email and password, then click **Sign in**. If the
account does not require MFA, the browser receives its login cookies and the
page reports success.

If JAVARA requires email OTP, it returns an `EMAIL_OTP` challenge and sends
a code to the account's email. Enter the code and click **Confirm email
code**. A successful response sets the login cookies. Do not share the code.

The page never shows access or refresh token values. In cookie mode,
JAVARA sends them as cookies and omits the token values from the JSON body.

## 5. Confirm the cookie can access a protected endpoint

Click **Check signed-in account**. The page calls
`GET /api/v1/auth/mfa`, a protected endpoint that returns the account's MFA
status.

When signed in, the page displays the account's allowed and enrolled
authentication methods. This confirms the browser sent the access cookie.
If you get `401`, sign in again and repeat the check.

## 6. Refresh and log out

Click **Refresh session**. The page sends the refresh cookie to JAVARA.
Expect a success message. With refresh-token rotation enabled, JAVARA
replaces the refresh cookie; the browser handles it automatically.

Click **Sign out**. Then click **Check signed-in account** again. The
protected request should fail with `401`, because logout cleared the
authentication cookies. This `401` after logout is the expected result.

## If something goes wrong

- **Browser reports a CORS error:** check the exact origin, set
  `allow-credentials: true`, and allow the `X-XSRF-TOKEN` header. Do not use
  `*` for the origin.
- **CSRF setup returns `404`:** cookie transport may not be enabled. Check
  that `app.security.jwt.transport` is `COOKIE`, then restart JAVARA.
- **A state-changing request returns `403`:** click **Check CSRF setup** and
  retry. The sample fetches a fresh token before each POST.
- **The browser does not keep cookies:** for this local HTTP example, use
  `cookie-secure: false`. Production must use HTTPS and secure cookies.
- **Login asks for a method other than email OTP:** this sample implements
  email OTP only. Enroll or choose email OTP for this test account, or extend
  the page to support the other method.
- **The protected request returns `401`:** the account may not be signed in,
  the session may have expired, or you may have signed out. Sign in again.

For production HTTPS, cross-site cookie settings, and refresh behavior, see
the [network security guide](../guide/network-security.md) and
[authentication protection guide](../guide/authentication-protection.md).
