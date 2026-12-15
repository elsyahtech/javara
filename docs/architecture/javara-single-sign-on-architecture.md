# JAVARA Single Sign-On Architecture

<p align="center">
  <img src="./javara-single-sign-on-architecture.png" alt="High-level JAVARA architecture" width="700" />
</p>

## Overview

JAVARA Central Authentication provides a shared sign-in service for connected
JAVARA websites and APIs. Users can sign in once and then use the applications
they are allowed to access without signing in separately to each one.

This sequence diagram describes a **logical authentication flow**, not a required
deployment topology. JAVARA Central Authentication names a responsibility and does not
necessarily run as a separate application or process. For example, a database-specific
starter may provide authentication as a built-in API in the same application. Check the
selected branch's documentation for its actual implementation and deployment model.

Because this service protects access to many applications, it is a critical
part of JAVARA. JAVARA uses OWASP ASVS Level 3 as a security reference for this
high-impact capability.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Client as JAVARA Website or Client
    participant IdP as External Identity Provider
    participant JAVARA as JAVARA Central Authentication
    participant Child as Child API

    User->>Client: Start sign-in
    Client->>JAVARA: Request authentication
    JAVARA-->>User: Redirect to external IdP
    User->>IdP: Authenticate
    IdP-->>User: Return authentication response
    User->>JAVARA: Submit response to JAVARA callback
    JAVARA->>IdP: Validate/exchange authentication response
    IdP-->>JAVARA: Verified external identity
    JAVARA->>JAVARA: Resolve local account, tenant, and JAVARA roles
    JAVARA-->>Client: Issue JAVARA-signed access token

    Client->>Child: Call API with JAVARA access token
    Child->>JAVARA: Obtain or refresh JAVARA public signing keys
    JAVARA-->>Child: Publish signing keys (JWKS)
    Child->>Child: Validate token and map claims to application roles
    Child-->>Client: Return authorized response
```

The external IdP authenticates the user, but JAVARA issues the token used for
authorization. The external IdP token or authentication response is not
forwarded to child APIs.

