# Tutorial: Require client certificates with inbound mTLS

Require a trusted client certificate for HTTPS connections to JAVARA.

## Before you start

- Complete the [local HTTPS tutorial](tls-https.md).
- Obtain a client certificate and a PKCS12 or JKS truststore that trusts it.
- Keep the truststore and its password outside source control.

## 1. Enable mTLS

Run:

```bash
make mtls-setup
```

Answer `Y`, enter the truststore path, and choose its type (`PKCS12` or `JKS`).
The command writes `config/mtls.yml` and requires TLS to be configured first.

## 2. Start JAVARA

Set the truststore password in the same terminal that starts the API:

```bash
read -r -s -p "Truststore password: " SERVER_SSL_TRUST_STORE_PASSWORD
printf '\n'
export SERVER_SSL_TRUST_STORE_PASSWORD
make run
```

## 3. Test both outcomes

Without a client certificate, the TLS handshake should fail. With a client
certificate signed by a CA in the truststore, the HTTPS request should reach
JAVARA:

```bash
curl --cert-type P12 --cert config/client.p12 \
  -i https://localhost:8080/
```

Replace `config/client.p12` with your client certificate file. Your curl
installation may prompt for its password. This setup protects inbound HTTPS;
it does not configure outbound mTLS to other services.

See the [network security guide](../guide/network-security.md#tls-and-mutual-tls)
for certificate requirements and safe disable/rotation procedures.
