# Network security configuration

## TLS and mutual TLS

TLS and mTLS are opt-in. By default, JAVARA does not terminate HTTPS itself.
For a deployment where a reverse proxy or load balancer handles public HTTPS,
keep application TLS disabled and secure the private connection between the
proxy and JAVARA according to the deployment network design.

To terminate HTTPS in the application, run:

```bash
make tls-setup
```

Provide a readable PKCS12 or JKS keystore path. The path must not contain
whitespace. Keep the keystore outside the repository and mount it into the
runtime environment. Set `SERVER_SSL_KEY_STORE_PASSWORD` through the process
environment or deployment secret manager; the password is not written to the
configuration file. Missing or invalid TLS material prevents startup.
`make tls-setup` writes `config/tls.yml` and adds its optional import to
`config/application.yml` when needed.

Inbound mTLS additionally requires clients to present certificates trusted by
JAVARA. Configure server TLS first, then run:

```bash
make mtls-setup
```

When enabled, client authentication is required (`need`), and the truststore
must contain the issuing CA or client certificates. Set
`SERVER_SSL_TRUST_STORE_PASSWORD` through the process environment or secret
manager. Clients without a trusted certificate cannot establish a connection.
This setup covers **inbound HTTPS only**; outbound mTLS to downstream services
is not currently configured by these commands.

The mTLS command refuses to enable client authentication unless application
TLS is configured. Disable mTLS before disabling application TLS. Each setup
command writes its own ignored file (`config/tls.yml` or `config/mtls.yml`)
and adds the optional import to `config/application.yml` when needed. Protect
keystores and truststores as secrets, rotate them through your deployment
process, and never commit them.

## Reverse proxies and client IPs

On Spring Boot 4.2, configure forwarded headers with
`server.request.header.forwarded.strategy`. The older
`server.forward-headers-strategy` property is deprecated.

Run `make server-setup` to choose direct or proxy mode. The command writes
`config/server.yml` and adds it as an optional import to
`config/application.yml`; both files are local and excluded from Git. Run
`make setup` or `make install` first. Choose `direct` to ignore forwarded
headers; this is the default. Choose `proxy` to enable framework handling; the
wizard shows a warning and asks for confirmation. Declining leaves the
configuration unchanged. Re-running the command asks before replacing
`config/server.yml`, so you can switch modes deliberately. The environment
variable `SERVER_REQUEST_HEADER_FORWARDED_STRATEGY`, when set, overrides the
YAML value. This command configures forwarded-header handling only; it does
not create a proxy, change the server bind address, or restrict network access.

The generated local configuration binds the API to loopback and does not
trust forwarded headers:

```yaml
server:
  request:
    header:
      forwarded:
        strategy: none
```

With `none`, rate limits use the address of the direct network peer. This is
the safe default for a directly exposed application. If a reverse proxy is in
front, requests will share the proxy's address until proxy handling is
explicitly enabled.

Choose proxy mode only when the application is reachable exclusively through
a reverse proxy or load balancer that you control:

```yaml
server:
  request:
    header:
      forwarded:
        strategy: framework
```

Equivalent environment variable:

```text
SERVER_REQUEST_HEADER_FORWARDED_STRATEGY=framework
```

`framework` makes Spring honor forwarded headers; it does not verify which
proxy sent them. `make server-setup` displays this warning and asks for
confirmation before enabling proxy mode. Keep the application port private so
only the proxy can connect, and configure the public-facing proxy to discard
client-supplied forwarding headers and write canonical ones.
JAVARA does not configure a trusted-proxy IP/CIDR allowlist; the deployment
owner chooses and maintains these network controls. If the application is
reachable directly, a client can supply those headers and influence the
forwarded request information Spring uses.

### Nginx at the public edge

When Nginx is the first trusted hop, overwrite the forwarding headers instead
of appending to values supplied by the client:

```nginx
location / {
    proxy_pass http://javara; # Replace with the private upstream/service name.
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
    proxy_set_header X-Forwarded-For $remote_addr;
    proxy_set_header X-Forwarded-Proto $scheme;
    proxy_set_header X-Forwarded-Host $host;
}
```

Do not expose the JAVARA listener publicly; allow connections to it only from
Nginx. If a CDN or load balancer sits in front of Nginx, trust only its known
source CIDRs and configure Nginx's real-IP handling before using
`$remote_addr`.

### Traefik behind an upstream load balancer

If Traefik receives requests from another load balancer, trust only that
load balancer's actual source addresses. Replace this documentation-only
address with the CIDR used in your network:

```yaml
entryPoints:
  websecure:
    address: ":443"
    forwardedHeaders:
      insecure: false
      trustedIPs:
        - "198.51.100.10/32"
```

Do not set `insecure: true`. Keep JAVARA's backend port private so clients
cannot bypass Traefik and send their own headers directly. `trustedIPs` is a
Traefik-side control; JAVARA itself does not validate proxy source addresses.

## Browser CORS and cookies

When a browser frontend calls JAVARA from another origin, list that exact
origin:

```yaml
app:
  web:
    cors:
      enabled: true
      allowed-origins:
        - https://app.example.com
      allow-credentials: true
```

Do not use `*` with credentials. Cookie transport also needs HTTPS in
production, a compatible `SameSite` setting, and CSRF protection. See the
[browser tutorial](../tutorial/browser-cookie-authentication.md) for a
complete request flow.
