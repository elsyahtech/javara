# Tutorial: Require client certificates with inbound mTLS

## What you will do

Require a trusted client certificate for HTTPS connections to JAVARA.

**Difficulty:** Advanced | **Time:** About 30-45 minutes
**Additional requirements:** A JDK with `keytool` and a completed local
[HTTPS setup](tls-https.md).

## Before you start

- Complete the [local HTTPS tutorial](tls-https.md).
- Run this only on a local test installation. The self-signed certificate
  created below is not for production.
- Install a JDK and confirm `keytool -help` works in your terminal.
- Run commands from the JAVARA repository root, the folder that contains
  `Makefile`.

## 1. Create a test client certificate

The client certificate identifies the caller to JAVARA. For this local
exercise, create one with `keytool`:

```bash
keytool -genkeypair \
  -alias javara-local-client \
  -keyalg RSA \
  -keysize 3072 \
  -storetype PKCS12 \
  -keystore config/javara-client.p12 \
  -validity 30 \
  -dname "CN=javara-local-client"
```

When asked, choose and confirm a local test password. When asked for the key
password, press Enter to use the same password as the keystore. If
`config/javara-client.p12` already exists, stop and choose another filename
instead of overwriting it.

Export the public certificate. This file is not secret:

```bash
keytool -exportcert \
  -alias javara-local-client \
  -keystore config/javara-client.p12 \
  -storetype PKCS12 \
  -rfc \
  -file config/javara-local-client.crt
```

Create a truststore and import that certificate:

```bash
keytool -importcert \
  -alias javara-local-client \
  -file config/javara-local-client.crt \
  -keystore config/javara-client-truststore.p12 \
  -storetype PKCS12
```

Choose a truststore password when prompted, then type `yes` to trust the
certificate. Keep the `.p12` files and both passwords private.

## 2. Enable mTLS

Run:

```bash
make mtls-setup
```

Answer `Y`, enter `config/javara-client-truststore.p12`, and choose
`PKCS12`. The command writes `config/mtls.yml` and requires TLS to be
configured first.

## 3. Start JAVARA

Set the truststore password in the same terminal that starts the API:

```bash
read -r -s -p "Truststore password: " SERVER_SSL_TRUST_STORE_PASSWORD
printf '\n'
export SERVER_SSL_TRUST_STORE_PASSWORD
make run
```

Enter the truststore password you chose when creating the truststore. Keep
JAVARA running in this terminal.

## 4. Test both outcomes

First make a request without a client certificate. The TLS handshake should
fail; that failure is expected:

```bash
curl -k -i https://localhost:8080/
```

Now make a request with the client certificate you created:

```bash
read -r -s -p "Client certificate password: " CLIENT_CERT_PASSWORD
printf '\n'
curl -k --cert-type P12 \
  --cert config/javara-client.p12 \
  --pass "$CLIENT_CERT_PASSWORD" \
  -i https://localhost:8080/
unset CLIENT_CERT_PASSWORD
```

Use the password you chose for `javara-client.p12`. Expect an HTTP response
from JAVARA; it may be `401` if the request has no login token. That still
confirms the TLS client-certificate check passed. The `-k` option is only
for this local self-signed HTTPS certificate. The password is not saved in
shell history, but the `--pass` value may be visible to local process-inspection
tools while `curl` is running; use this only on your own test computer.

This setup protects inbound HTTPS. It does not configure outbound mTLS to
other services. For production, use a certificate issued by your
organization's approved certificate authority and follow its certificate
rotation process.

See the [network security guide](../guide/network-security.md#tls-and-mutual-tls)
for certificate requirements and safe disable/rotation procedures.
