# Tutorial: Configure forwarded headers from a trusted proxy

Tell JAVARA to use client and scheme information supplied by an upstream
reverse proxy.

## Before you start

- Complete a local JAVARA installation.
- Put the application behind a proxy that you control.
- Configure the proxy to remove incoming forwarded headers and write its own.
- Keep the JAVARA application port private to the proxy.

Do not enable proxy mode when clients can connect directly to JAVARA.

## 1. Enable proxy mode

Run:

```bash
make server-setup
```

Choose `proxy`, then confirm forwarded-header handling. The command writes
`config/server.yml`. Restart JAVARA:

```bash
make run
```

The setup uses Spring's forwarded-header strategy. It does not authenticate
the proxy or verify who sent the headers; network isolation and proxy header
rewriting provide that trust boundary.

## 2. Verify the deployment

Send a request through the proxy and check the application logs or generated
absolute URLs. Confirm they use the public HTTPS host, not the internal
JAVARA address.

If clients can bypass the proxy, restore `direct` mode with `make server-setup`.
See the [network security guide](../guide/network-security.md#reverse-proxies-and-client-ips)
for Nginx, Traefik, and client-IP details.
