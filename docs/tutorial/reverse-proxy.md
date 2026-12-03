# Tutorial: Configure forwarded headers from a trusted proxy

## What you will do

Run a local Nginx reverse proxy in front of JAVARA, configure JAVARA to accept
the proxy's forwarded request information, and send a request through Nginx.
This is a local HTTP demonstration, not a production HTTPS configuration.

A reverse proxy receives a browser or API request and passes it to JAVARA.
Forwarded headers tell JAVARA which host, protocol, and client address the
proxy received. JAVARA trusts those headers only when proxy mode is enabled,
so the proxy must remove caller-supplied values and write its own.

**Difficulty:** Advanced | **Time:** About 20-30 minutes
**Additional requirements:** Docker, a running local JAVARA server, and an
available port `8081`.

## Before you start

- Complete the [first API tutorial](first-api-workflow.md) and keep JAVARA
  running locally on port `8080`.
- Have Docker running. This tutorial starts Nginx in a separate container.
- Make sure port `8081` is available for the local proxy.
- Run the commands below from the JAVARA repository root, the folder that
  contains `Makefile`.
- Use this local HTTP example only on your own computer. A production setup
  must use HTTPS and keep the JAVARA application port private to the proxy.

## 1. Create the local Nginx configuration

Create a folder for the local proxy configuration:

```bash
mkdir -p config/nginx
```

In VS Code, create `config/nginx/javara.conf` and paste in:

```nginx
server {
    listen 8081;
    server_name localhost;

    location / {
        proxy_pass http://host.docker.internal:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_set_header X-Forwarded-Port $server_port;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header Forwarded "";
        proxy_set_header X-Forwarded-Prefix "";
    }
}
```

This config makes Nginx replace forwarded headers supplied by the caller
instead of passing them through. Docker Desktop on macOS and Windows provides
the `host.docker.internal` address so the Nginx container can reach JAVARA
running on your computer. On Linux, add
`--add-host host.docker.internal:host-gateway` to the `docker run` command in
step 3 if that address does not resolve.

## 2. Tell JAVARA to trust the proxy

From the repository root, run:

```bash
make server-setup
```

Choose `proxy`, then answer `Y` to enable forwarded-header handling. If the
setup asks whether to replace an existing `config/server.yml`, answer `Y`
only if you want to replace that local file. The setup writes the
`framework` forwarded-header strategy.

Stop the existing JAVARA process with `Ctrl+C` in its terminal, then start it
again:

```bash
make run
```

Keep the JAVARA terminal open.

## 3. Start the local Nginx proxy

Open another terminal at the JAVARA repository root and start Nginx:

```bash
docker run --rm --name javara-nginx-proxy \
  -p 8081:8081 \
  -v "$PWD/config/nginx/javara.conf:/etc/nginx/conf.d/default.conf:ro" \
  nginx:stable-alpine
```

Keep this terminal open too. On Linux, if Docker cannot resolve the host
address, stop the container with `Ctrl+C` and add the Linux host mapping:

```bash
docker run --rm --name javara-nginx-proxy \
  --add-host host.docker.internal:host-gateway \
  -p 8081:8081 \
  -v "$PWD/config/nginx/javara.conf:/etc/nginx/conf.d/default.conf:ro" \
  nginx:stable-alpine
```

## 4. Send a request through the proxy

Open a third terminal and request JAVARA through Nginx:

```bash
curl -i http://localhost:8081/
```

Expect `200 OK` and JAVARA's welcome response. Port `8081` is the proxy;
port `8080` is JAVARA. Nginx forwards the request to port `8080` and writes
the forwarding headers shown in its config. This check proves the request
passes through Nginx to JAVARA; the welcome response does not display the
forwarded host or address values.

## 5. Stop the local test

Press `Ctrl+C` in the Nginx terminal. Because the container was started with
`--rm`, Docker removes that test container when it stops. Stop JAVARA with
`Ctrl+C` in its terminal when you are finished.

This local example does not make the application port private: your computer
can still reach port `8080` directly. In production, use a firewall or
private container network so outside clients can reach JAVARA only through
the trusted proxy. Configure the proxy to terminate HTTPS and set
`X-Forwarded-Proto` to `https`. Forwarded-header mode does not authenticate
the proxy; network isolation and header replacement are the trust boundary.

See the [network security guide](../guide/network-security.md#reverse-proxies-and-client-ips)
for production proxy, HTTPS, and client-IP requirements.
