# JAVARA Use Case Diagram

## Overview

The diagram distinguishes platform administration from tenant operations. Actor
connections show who uses each capability; the links are conceptual and are not a
sequence of request steps.

```mermaid
flowchart TB
    subgraph Actors["Actors"]
        direction LR
        BootstrapAdmin(["Bootstrap Admin<br/>(Platform)"])
        TenantAdmin(["Tenant<br/>Administrator"])
        TenantUser(["Tenant User"])
        ExternalIdP(["External Identity<br/>Provider"])
    end

    subgraph Javara["JAVARA"]
        direction TB
        subgraph Platform["Platform administration"]
            direction LR
            Install["Administer JAVARA<br/>platform"]
            Infrastructure["Manage platform<br/>infrastructure"]
            TenantSetup["Set up tenants and<br/>their tenant keys"]
        end
        subgraph Identity["Authentication and access"]
            direction LR
            SignIn["Start sign-in"]
            VerifyIdentity["Verify<br/>identity"]
            ResolveIdentity["Resolve identity"]
            IssueToken["Issue JAVARA<br/>token"]
        end
        subgraph TenantOps["Tenant operations"]
            direction LR
            UseServices["Use web app<br/>or protected API"]
            LocalRoles["Resolve membership and<br/>authorize capability"]
            TenantContent["Manage members,<br/>roles, and content"]
            TenantData["Access tenant<br/>data"]
        end
    end

    BootstrapAdmin --- Install
    BootstrapAdmin --- Infrastructure
    BootstrapAdmin --- TenantSetup
    BootstrapAdmin -. "superuser access" .-> TenantData
    TenantSetup -. "tenant keys identify request scope" .-> UseServices

    TenantAdmin --- TenantContent
    TenantAdmin --- UseServices
    TenantUser --- UseServices
    TenantUser --- SignIn
    TenantAdmin --- SignIn
    ExternalIdP --- VerifyIdentity

    SignIn --- VerifyIdentity
    VerifyIdentity --- ResolveIdentity
    ResolveIdentity --- IssueToken
    IssueToken --- UseServices
    UseServices --- LocalRoles
    LocalRoles --- TenantData
    TenantContent --- TenantData

    classDef actor fill:#fff,stroke:#333,stroke-width:1.5px,color:#111
    class BootstrapAdmin,TenantAdmin,TenantUser,ExternalIdP actor
```

**Important:** The Bootstrap Admin has platform-level superuser authority and can
technically inspect, change, or remove data across tenants. Tenant membership and
authorization isolate ordinary tenant users from one another; they do not prevent the
Bootstrap Admin from reaching tenant data. The Tenant Administrator remains responsible
for managing tenant content in day-to-day operations.

For tenant-scoped requests, an active Bootstrap Admin bypasses tenant membership and
tenant-role permission checks through platform authority, but still requires a valid
account/token and a valid active tenant context. These actions must be audited. In
`SINGLE`, first-run bootstrap additionally assigns the Bootstrap Admin a Tenant
Administrator membership/role for the sole tenant.

## Actor Responsibilities

### User

A user signs in with JAVARA-managed credentials or through an external identity provider.
Login authenticates the identity and issues a JAVARA-standard JWT. On each protected
request, the Child API validates the token, resolves tenant context, checks membership
status, and authorizes the requested capability using Redis/PostgreSQL authorization data
and the API's capability policy. In `SHARED` mode, `X-Tenant-Key` selects the tenant for
that request. In `SINGLE` mode, first-run bootstrap creates exactly one internal tenant
with a stable generated key; requests resolve that tenant automatically and do not send
`X-Tenant-Key`.

### Bootstrap Admin (Platform)

The Bootstrap Admin is JAVARA's highest-privilege platform account. The word *Bootstrap*
does not mean this is a temporary setup account: it identifies the privileged account
entrusted with administering the JAVARA application as a whole.

Its responsibility is the **platform engine and infrastructure**, not day-to-day ownership
of each tenant's business content. Platform work includes administering the JAVARA
installation, its configuration and services, infrastructure, and platform-level tenant
setup. This authority is global to the JAVARA platform and is not limited to one tenant's
administrator role.

Think of it like `root` on Unix-like systems or the `Administrators` group on Windows:
this account has full authority over the platform that runs the application. This means
the Bootstrap Admin can technically inspect, modify, or remove data across tenants,
including by exercising platform or infrastructure privileges. Tenant isolation protects
ordinary tenant users from one another; it is not a barrier against this superuser.

The Bootstrap Admin is not inherently the day-to-day content administrator for every
tenant. Tenant-specific administrative actions include the target tenant context, such as
`X-Tenant-Key`; that context does not remove the Bootstrap Admin's underlying platform
authority.

In `SINGLE` mode, first-run bootstrap also creates an active membership and Tenant
Administrator assignment for the Bootstrap Admin in the sole internal tenant. This gives
the same account both distinct authorities: platform-root authority and tenant-scoped
administrative authority. In `SHARED` mode, tenant creation is a later platform operation;
the Bootstrap Admin explicitly provisions each tenant and its initial Tenant Administrator.
JAVARA generates each tenant key and creates a tenant-owned Tenant Administrator role.
The first Tenant Administrator is assigned through a one-time invitation. SMTP must be
configured before JAVARA can run and before any tenant can be created. A tenant's identity
model defaults to `GLOBAL` and cannot be changed after tenant accounts exist.

### Tenant Administrator

A Tenant Administrator manages that tenant's members, roles, content, and business data.
Their authority is scoped to their tenant; they do not administer JAVARA's underlying
infrastructure or platform-wide configuration. Each tenant remains responsible for its own
content even though all tenants may share the same JAVARA installation and database.
Permission definitions, role creation, and role-permission assignments are performed
through authorized JAVARA endpoints, not through Child API CRUD endpoints. JAVARA supplies
a curated tenant-administration permission baseline; domain permissions are assigned to
roles explicitly as needed.

### External Identity Provider

The external identity provider authenticates the user and proves the external identity.
JAVARA resolves the corresponding identity and issues the platform-standard JWT. The
Child API performs request-time authorization using JAVARA membership and role/permission
data; in `SHARED` mode, `X-Tenant-Key` supplies the tenant context. The Child API maps
business operations to permission keys and does not create or manage those definitions.
An independent Child API database cannot access central authorization data; its supported
authorization mode remains to be decided.

## Understanding the Boundary

The distinction is about **what is being administered**, not simply who has the word
"admin" in their title:

| Responsibility | Bootstrap Admin (Platform) | Tenant Administrator |
| :--- | :--- | :--- |
| JAVARA engine, installation, and infrastructure | Full platform responsibility | No |
| Platform-wide configuration and tenant setup | Yes | No |
| Tenant members, roles, and business content | Can technically access and modify data across tenants; in `SINGLE`, also assigned Tenant Administrator for the sole tenant | Responsible within their tenant |
| Scope | The JAVARA installation | The tenant selected for the request in `SHARED` mode |

In short: **the Bootstrap Admin operates and controls JAVARA; each Tenant Administrator
manages the content and business activity of their own tenant.** The Bootstrap Admin's
platform privilege includes technical access across tenant boundaries, but does not make
the account the routine content administrator for every tenant.
