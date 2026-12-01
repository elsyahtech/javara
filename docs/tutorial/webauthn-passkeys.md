# Tutorial: Enroll and use a passkey

Enroll a WebAuthn passkey from a browser client, then use it for login.

## Before you start

- Start with a USER account on a local JAVARA instance.
- Use a browser client with WebAuthn support and a compatible authenticator.
- The client must be able to sign in and retain the USER's access token.
- Serve the client from `localhost` or HTTPS.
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

  For a different client origin, use that exact origin in both lists and set
  `relying-party-id` to its hostname. The examples below use JAVARA at
  `http://localhost:8080`.

For browser clients, install `@simplewebauthn/browser`:

```bash
npm install @simplewebauthn/browser
```

Run that command in your browser application's directory, not in the JAVARA
repository. JAVARA provides the API but does not include a browser UI. The
following snippets belong in your own browser client.

Add these imports at the top of the client module. The examples below are
steps to add to that same browser client.

```javascript
import {
  startAuthentication,
  startRegistration
} from "@simplewebauthn/browser";
```

## 1. Request passkey registration options

From the signed-in browser client, send the current password and access token.
Keep `accessToken` in the client's authenticated session:

```javascript
const apiOrigin = "http://localhost:8080";

const response = await fetch(
  `${apiOrigin}/api/v1/auth/mfa/passkeys/enroll/options`,
  {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${accessToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ currentPassword: "<USER_PASSWORD>" })
  }
);
const result = await response.json();

if (!response.ok) {
  throw new Error(`Could not start enrollment: ${response.status}`);
}

const enrollment = result.data;
```

Keep `enrollment.challengeId` and `enrollment.options` for the next request.

## 2. Create and save the passkey

Pass the options to the browser's WebAuthn API through
`@simplewebauthn/browser`, then send its returned credential to JAVARA:

```javascript
const credential = await startRegistration({
  optionsJSON: enrollment.options
});

const saved = await fetch(`${apiOrigin}/api/v1/auth/mfa/passkeys/enroll`, {
  method: "POST",
  headers: {
    "Authorization": `Bearer ${accessToken}`,
    "Content-Type": "application/json"
  },
  body: JSON.stringify({
    challengeId: enrollment.challengeId,
    label: "My laptop",
    credential
  })
});

if (!saved.ok) {
  throw new Error(`Passkey enrollment failed: ${saved.status}`);
}
```

Expect `200 OK` with `WEBAUTHN` in the enrolled methods. Enrollment revokes
active sessions; sign in again before the next step.

## 3. Sign in with the passkey

```javascript
const loginResponse = await fetch(`${apiOrigin}/api/v1/auth/login`, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({
    email: "<USER_EMAIL>",
    password: "<USER_PASSWORD>",
    mfaMethod: "WEBAUTHN"
  })
});
const loginResult = await loginResponse.json();

if (loginResponse.status !== 202) {
  throw new Error(`Passkey challenge was not issued: ${loginResponse.status}`);
}

const challenge = loginResult.data.mfaChallenge;

const credential = await startAuthentication({
  optionsJSON: challenge.options
});

const verified = await fetch(
  `${apiOrigin}/api/v1/auth/mfa/login/passkey/verify`,
  {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      challengeId: challenge.challengeId,
      credential
    })
  }
);

if (!verified.ok) {
  throw new Error(`Passkey sign-in failed: ${verified.status}`);
}
```

Expect `200 OK` with access and refresh tokens. See the
[MFA guide](../guide/mfa.md) for required passkey enrollment, recovery, and
phishing-resistant profile settings.
