# Tutorial: Enable local HTTPS

## What you will do

Generate a local test keystore, configure application TLS, and check the HTTPS
endpoint.

**Difficulty:** Intermediate | **Time:** About 15-20 minutes

## Before you start

- Use a local JAVARA checkout with installation already completed.
- Open a terminal at the JAVARA repository root, the folder that contains
  `Makefile`.
- Install a Java Development Kit (JDK). The `keytool` command used below is
  included with the JDK. Check that it is available by running
  `keytool -help`.
- Use this only for local testing. The certificate generated here is
  self-signed and must not be used by a public or production server.

## 1. Create a test keystore

From the repository root, run:

```bash
keytool -genkeypair \
  -alias javara-local \
  -keyalg RSA \
  -keysize 3072 \
  -storetype PKCS12 \
  -keystore config/javara-local.p12 \
  -validity 30 \
  -dname "CN=localhost" \
  -ext "SAN=DNS:localhost,IP:127.0.0.1"
```

When prompted, enter a password and remember it for the next step. The
password does not appear while you type. If the file
`config/javara-local.p12` already exists, stop and choose a different test
filename so you do not overwrite a keystore you need.

## 2. Configure TLS

Run the setup command:

```bash
make tls-setup
```

Answer `Y`, enter `config/javara-local.p12`, and choose `PKCS12`. The command
writes `config/tls.yml`; it does not store the keystore password.

Provide the password in the terminal where JAVARA will run:

```bash
read -r -s -p "Keystore password: " SERVER_SSL_KEY_STORE_PASSWORD
printf '\n'
export SERVER_SSL_KEY_STORE_PASSWORD
```

If JAVARA is already running, stop it with `Ctrl+C` in its terminal. Then
start it from the repository root in the same terminal where you entered and
exported the password:

```bash
make run
```

## 3. Check HTTPS

In another terminal, request the local endpoint:

```bash
curl -k -i https://localhost:8080/
```

Expect `200 OK`. `-k` is only for this self-signed local certificate. Do not
disable certificate verification in deployed clients.

See the [network security guide](../guide/network-security.md#tls-and-mutual-tls)
for production certificates and reverse-proxy setups.
