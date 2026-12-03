# Tutorial: Enroll and use a passkey

## What you will do

This tutorial starts with an empty folder and builds a small browser page for
testing passkeys with a local JAVARA server. No existing browser application
is required.

In this tutorial:

- JAVARA is the server. It checks passwords, creates login challenges, and
  verifies the result.
- The browser client is the web page you create below. It asks JAVARA for
  work, then asks the browser to show the passkey prompt.
- A passkey is a sign-in credential saved by a device or password manager.
- A challenge is a short-lived request from JAVARA. Use the `challengeId`
  only with the method and purpose returned with that challenge.
- A credential/assertion is the signed response created by the browser and
  authenticator. Do not type a made-up value or replace it with a string.

**Difficulty:** Advanced | **Time:** About 60-90 minutes
**Additional requirements:** Node.js/npm, working email delivery and inbox
access, a WebAuthn-capable browser, and an available passkey authenticator.

## Before you start

- Run JAVARA locally at `http://localhost:8080`.
- Complete the [first API tutorial](first-api-workflow.md) with
  `BEARER` token transport. Create a verified USER account and keep its
  password available. This example sends an access token in the
  `Authorization` header; it does not implement cookie transport. If you
  selected cookies during installation, use a separate local setup or follow
  the [cookie-authentication tutorial](browser-cookie-authentication.md)
  instead.
- Have email OTP enrolled and be able to receive its email code. This tutorial
  uses email OTP once to get a temporary access token for passkey enrollment.
  If email OTP is not enrolled, follow the
  [email OTP tutorial](mfa-email-otp.md) first. It also explains how to
  confirm that the email code arrives.
- Have Node.js and npm installed. Check by running `node --version` and
  `npm --version` in a terminal. If either command is not found, install the
  current Node.js LTS version from [nodejs.org](https://nodejs.org/) and open
  a new terminal.
- Use a browser that supports passkeys and an authenticator available on the
  computer, such as a device passkey or a compatible security key.
- Use `localhost` for this local test. Browsers allow WebAuthn on `localhost`
  as a secure development origin.
- Add these settings to the existing `app` section in
  `config/application.yml`:

  ```yaml
  app:
    web:
      cors:
        enabled: true
        allowed-origins:
          - http://localhost:3000
    security:
      mfa:
        enabled: true
        allowed-methods:
          - EMAIL_OTP
          - WEBAUTHN
        relying-party-id: localhost
        allowed-origins:
          - http://localhost:3000
  ```

  Add or merge these child settings into the existing `app` configuration;
  do not create a second top-level `app:` section. Keep any existing MFA
  methods that you still use. The browser address below is
  `http://localhost:3000`, so that exact origin must be allowed in both
  origin lists. `relying-party-id` is the host name only: use `localhost`,
  not `localhost:3000`.

  Stop the running server with `Ctrl+C`, then restart JAVARA after changing
  this configuration. The examples below use the API address
  `http://localhost:8080`.

## 1. Create the browser-client folder

Open a second terminal window. Keep JAVARA running in the first terminal.
Create the browser-client folder and move into it:

```bash
mkdir javara-passkey-client
cd javara-passkey-client
```

If `javara-passkey-client` already exists, run only `cd javara-passkey-client`.
Use this folder name for the rest of the tutorial; the commands below assume
you are inside it.

Initialize the folder and install the browser package and Vite:

```bash
npm init -y
npm install @simplewebauthn/browser
npm install --save-dev vite
npm pkg set type=module
npm pkg set 'scripts.dev=vite --host localhost --port 3000'
mkdir -p src
```

If this folder already contains `package.json`, skip `npm init -y`. The other
setup commands can be rerun from this folder.

What these commands do:

- `npm init -y` creates `package.json`, the file npm uses to list this
  browser project's packages and commands. Skip it if `package.json` already
  exists.
- `npm install @simplewebauthn/browser` installs the browser's passkey helper
  library. Skip it if you already installed it in this folder.
- `npm install --save-dev vite` installs Vite, a small local web server for
  showing your page in a browser.
- `npm pkg set ...` tells npm that the JavaScript uses browser-style modules
  and adds a `dev` command that serves the page at `http://localhost:3000`.
- `mkdir -p src` creates a folder for the page's JavaScript file. If it
  already exists, this command leaves it in place.

## 2. Create the page

In VS Code, open the browser-client folder. Create a file named `index.html`
in that folder. This file is the page the browser will open:

```html
<!doctype html>
<html lang="en">
  <head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>JAVARA passkey test client</title>
  </head>
  <body>
    <main>
      <h1>JAVARA passkey test</h1>
      <p>Use this page only with your local JAVARA instance.</p>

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
        Email sign-in code
        <input id="otp-code" inputmode="numeric" autocomplete="one-time-code">
      </label>
      <br>
      <label>
        Name for this passkey
        <input id="passkey-label" value="Test computer">
      </label>
      <br>
      <button id="request-otp" type="button">1. Send email sign-in code</button>
      <button id="confirm-otp" type="button">2. Confirm email code</button>
      <button id="enroll" type="button">Enroll passkey</button>
      <button id="sign-in" type="button">Sign in with passkey</button>
      <button id="required-enroll" type="button">
        Enroll passkey during required sign-in
      </button>
      <pre id="status">Ready</pre>
    </main>
    <script type="module" src="/src/main.js"></script>
  </body>
</html>
```

The page has four input fields and five buttons. The first two buttons
sign in with email OTP so the page can get an access token for enrollment. The
page keeps that token in memory and does not display or save it. The next
button enrolls the passkey, and the next tests passkey sign-in. The last button
tests required passkey enrollment during login for a fresh account with no
enrolled MFA. The status area shows progress and errors.

## 3. Add the browser actions

In the `src` folder, create a file named `main.js`. Copy this code into it:

```javascript
import {
  startAuthentication,
  startRegistration
} from "@simplewebauthn/browser";

const apiOrigin = "http://localhost:8080";
const status = document.querySelector("#status");
let emailOtpChallengeId = null;
let accessToken = null;

function value(id) {
  return document.querySelector(`#${id}`).value;
}

async function post(path, body, accessToken) {
  const headers = { "Content-Type": "application/json" };
  if (accessToken) {
    headers.Authorization = `Bearer ${accessToken}`;
  }

  const response = await fetch(`${apiOrigin}${path}`, {
    method: "POST",
    headers,
    body: JSON.stringify(body)
  });
  const result = await response.json();

  if (!response.ok) {
    throw new Error(result.error || result.message || `HTTP ${response.status}`);
  }

  return result;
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

async function requestEmailOtp() {
  const login = await post("/api/v1/auth/login", {
    email: value("email").trim(),
    password: value("password"),
    mfaMethod: "EMAIL_OTP"
  });
  const challenge = login.data?.mfaChallenge;

  if (!challenge || challenge.method !== "EMAIL_OTP") {
    throw new Error(
      "JAVARA did not issue an EMAIL_OTP challenge. Check that email OTP is enrolled and allowed for this account."
    );
  }

  emailOtpChallengeId = challenge.challengeId;
  status.textContent =
    "JAVARA sent a sign-in code by email. Enter that code, then click Confirm email code.";
}

async function confirmEmailOtp() {
  if (!emailOtpChallengeId) {
    throw new Error("First click Send email sign-in code.");
  }

  const result = await post("/api/v1/auth/mfa/login/otp/verify", {
    challengeId: emailOtpChallengeId,
    code: value("otp-code").trim()
  });

  accessToken = result.data?.accessToken;
  if (!accessToken) {
    throw new Error("Sign-in finished but no access token was returned.");
  }

  emailOtpChallengeId = null;
  document.querySelector("#otp-code").value = "";
  status.textContent =
    "Email sign-in is complete. A temporary access token is held in this page's memory for passkey enrollment; it is not displayed or saved.";
}

async function enrollPasskey() {
  if (!accessToken) {
    throw new Error(
      "First complete the email sign-in steps to get an access token for enrollment."
    );
  }

  const started = await post(
    "/api/v1/auth/mfa/passkeys/enroll/options",
    { currentPassword: value("password") },
    accessToken
  );
  const enrollment = started.data;

  const credential = await startRegistration({
    optionsJSON: enrollment.options
  });

  await post(
    "/api/v1/auth/mfa/passkeys/enroll",
    {
      challengeId: enrollment.challengeId,
      label: value("passkey-label").trim() || "Test computer",
      credential
    },
    accessToken
  );

  status.textContent =
    "Passkey enrolled. JAVARA revoked active sessions. Sign in again before testing passkey login.";
  accessToken = null;
}

async function signInWithPasskey() {
  const login = await post("/api/v1/auth/login", {
    email: value("email").trim(),
    password: value("password"),
    mfaMethod: "WEBAUTHN"
  });
  const challenge = login.data?.mfaChallenge;

  if (!challenge) {
    throw new Error("JAVARA did not return an MFA challenge.");
  }
  if (challenge.method !== "WEBAUTHN") {
    throw new Error(
      `JAVARA returned a ${challenge.method} challenge. ` +
      "Passkey verification needs a WEBAUTHN challenge. Do not send an EMAIL_OTP challenge to the passkey endpoint."
    );
  }

  const credential = await startAuthentication({
    optionsJSON: challenge.options
  });

  await post("/api/v1/auth/mfa/login/passkey/verify", {
    challengeId: challenge.challengeId,
    credential
  });

  status.textContent =
    "Passkey sign-in succeeded. JAVARA returned tokens; this test page does not display or save them.";
}

async function enrollRequiredPasskeyAtLogin() {
  const login = await post("/api/v1/auth/login", {
    email: value("email").trim(),
    password: value("password")
  });
  const challenge = login.data?.mfaChallenge;

  if (!challenge?.challengeId || challenge.action !== "ENROLL") {
    throw new Error(
      "Expected an ENROLL challenge. Use a fresh account with no enrolled MFA and required MFA enabled."
    );
  }
  if (challenge.method !== "WEBAUTHN" || !challenge.options) {
    throw new Error(
      "Expected a WEBAUTHN enrollment challenge. Check the required default method."
    );
  }

  const credential = await startRegistration({
    optionsJSON: challenge.options
  });

  await post("/api/v1/auth/mfa/login/passkey/enroll", {
    challengeId: challenge.challengeId,
    label: value("passkey-label").trim() || "Test computer",
    credential
  });

  status.textContent =
    "Required passkey enrollment succeeded. Login completed; tokens are not displayed or saved.";
}

document.querySelector("#request-otp").addEventListener("click", () => {
  run("request-otp", requestEmailOtp);
});
document.querySelector("#confirm-otp").addEventListener("click", () => {
  run("confirm-otp", confirmEmailOtp);
});
document.querySelector("#enroll").addEventListener("click", () => {
  run("enroll", enrollPasskey);
});
document.querySelector("#sign-in").addEventListener("click", () => {
  run("sign-in", signInWithPasskey);
});
document.querySelector("#required-enroll").addEventListener("click", () => {
  run("required-enroll", enrollRequiredPasskeyAtLogin);
});
```

The browser creates the `credential` object after you approve its passkey
prompt. Keep it as an object; do not replace it with text such as `"xxxx"`.
The code does not print or save access tokens or credentials.

## 4. Start the browser page

In the browser-client terminal, run:

```bash
npm run dev
```

Vite prints a local address. Open `http://localhost:3000` in your browser.
Keep this exact address to match the CORS and WebAuthn origin settings above.
If the page cannot reach JAVARA, check that JAVARA is running and that both
origin lists contain `http://localhost:3000`.

### Browser-client reference

The screenshot shows the local test page created in this tutorial. Use it to
identify the account fields and the email-code, enrollment, and passkey
sign-in actions. The screenshot predates the required-enrollment button now
included in the tutorial code below. Only use this page with your local JAVARA
instance; do not share the email code or account credentials.

![JAVARA local passkey test page with email sign-in and passkey actions](javara-passkey.png)

## 5. Sign in with email OTP to prepare enrollment

Enter the USER account email and password. Click **1. Send email sign-in
code** once. JAVARA should send an OTP email. Check the inbox for the
sign-in-verification code; do not share the code.

Enter the code in **Email sign-in code** and click **2. Confirm email code**.
The page sends the code with the challenge ID from the immediately preceding
login response. A successful response contains an access token. The page
keeps that token in memory for the next step; it does not display it or save
it to a file. If you reload the page, repeat these two email sign-in steps.

## 6. Enroll a passkey

Click **Enroll passkey**. The browser opens its passkey prompt. Follow the
prompt to create a passkey on your device or authenticator. The page sends
the browser-created credential and enrollment challenge to JAVARA.

Enrollment should succeed with `200 OK`. To confirm it, call
`GET /api/v1/auth/mfa` using an authenticated API client and check that
`WEBAUTHN` appears under `enrolledMethods`. `allowedMethods` means the
deployment permits a method; `enrolledMethods` means this account has
actually set it up.

Enrollment revokes active sessions for security. Sign in again before the
next step. The test page clears its temporary access token after enrollment.
If you do not have another API client for the confirmation request, continue
to the next step: the `WEBAUTHN` login challenge is the practical check that
the passkey was enrolled.

## 7. Sign in with the passkey

Enter the account email and password again, then click **Sign in with passkey**.
The page asks JAVARA for a login challenge with `mfaMethod: "WEBAUTHN"`.
The response must say `method: "WEBAUTHN"` and include `options`.

The browser uses those options to open the authenticator prompt. After you
approve it, the browser creates a signed assertion. The page sends that
assertion and the new `challengeId` to
`POST /api/v1/auth/mfa/login/passkey/verify`.

Expect `200 OK`. JAVARA returns access and refresh tokens. This sample page
does not display or store them.

The tutorial is complete when the browser reports success for passkey sign-in.
You may stop the Vite server with `Ctrl+C` in its terminal. Keep your passkey
on the device if you want to use it again; to remove it, use the device's
passkey/password-manager settings and JAVARA's MFA settings.

## Optional: Test required passkey enrollment during login

This flow tests
`POST /api/v1/auth/mfa/login/passkey/enroll`. It is different from the normal
enrollment button above. First create and verify a separate local USER account
with no enrolled MFA methods, following the
[account-lifecycle tutorial](account-lifecycle.md). The existing test account
from the earlier steps already has a passkey, so its login challenge is
`VERIFY`, not `ENROLL`.

For a local test only, back up your configuration and set the MFA policy so
new accounts must enroll WebAuthn:

```yaml
app:
  security:
    mfa:
      enabled: true
      required: true
      profile: STANDARD
      default-method: WEBAUTHN
      allowed-methods:
        - WEBAUTHN
      relying-party-id: localhost
      allowed-origins:
        - http://localhost:3000
```

Keep the browser origin allowed by the existing CORS configuration too. This
policy affects every account in this local JAVARA instance. Do not apply it to
a shared or production environment. Restart JAVARA after changing the local
configuration.

The login for the new account should return `202` with a
`WEBAUTHN` challenge whose action is `ENROLL` and whose `options` contain
WebAuthn creation options. The full `index.html` and `src/main.js` examples in
Steps 2 and 3 already include the button and handler. If you copied an earlier
version of those examples, update your local files to include them once.

Reload the browser page, enter the fresh account's email and
password, then click **Enroll passkey during required sign-in**. The browser
will prompt you to create a new passkey credential for this account; the same
device/authenticator may be used, but do not reuse another account's
credential. Expect `200 OK`. A later login for this account uses the normal
`WEBAUTHN` `VERIFY` challenge and the **Sign in with passkey** button. If the
login response instead has `action: VERIFY`, use an account without an
enrolled factor; if it has another method, check the local MFA policy.

After testing, restore the backed-up local configuration and restart JAVARA.

### Local test evidence

The recorded local browser results for ordinary passkey enrollment/sign-in and
required enrollment during login are `OPS-MAN-016` and `OPS-MAN-017` in the
[functional/operational test record](../assessments/functional-operational-testing.md).
The same results are cross-referenced as supplementary evidence `MAN-E010` in
the [ASVS evidence ledger](../security/assessment/evidence-ledger.md). These
records cover only the observed local flows; they are not a full ASVS
verification.

## If something goes wrong

- If the page says `Failed to fetch` and the browser Console says the request
  was blocked by CORS or that `Access-Control-Allow-Origin` is missing,
  JAVARA did not allow the browser page's origin. In the existing
  `app.web.cors` section of `config/application.yml`, set `enabled: true` and
  add the exact origin `http://localhost:3000` under `allowed-origins`.
  Keep the existing `allowed-headers` entries, including `Content-Type`.
  Fresh local configurations have CORS disabled until an origin is added.
  Save the file, stop JAVARA with `Ctrl+C`, and restart it with `make run`.
  Reload the browser page and try **1. Send email sign-in code** once more.
- If login returns `method: "EMAIL_OTP"`, do not send that challenge to the
  passkey endpoint. The challenge is for OTP, not passkey. Check that
  `WEBAUTHN` is enrolled for the account and request login with
  `mfaMethod: "WEBAUTHN"`.
- If the passkey endpoint returns `401` with an invalid/expired/used
  challenge message, use the `challengeId` from the most recent
  `WEBAUTHN` login challenge. Do not reuse an enrollment challenge, an OTP
  challenge, or an older challenge.
- If the browser prompt does not appear, use the page at exactly
  `http://localhost:3000`, check the allowed origins above, and confirm the
  browser/device has a passkey authenticator available.
- Do not use `curl` with a hand-written credential to test successful
  passkey authentication. `curl` cannot ask the browser's authenticator to
  create the signed assertion.

For recovery and deployment security settings, see the
[MFA guide](../guide/mfa.md). A local test does not by itself prove that a
production deployment meets a security standard.
