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
            TenantSetup["Set up<br/>tenants"]
        end
        subgraph Identity["Authentication and access"]
            direction LR
            SignIn["Start sign-in"]
            VerifyIdentity["Verify<br/>identity"]
            ResolveAccess["Resolve tenant<br/>and permissions"]
            IssueToken["Issue JAVARA<br/>token"]
        end
        subgraph TenantOps["Tenant operations"]
            direction LR
            UseServices["Use web app<br/>or protected API"]
            TenantContent["Manage members,<br/>roles, and content"]
            TenantData["Access tenant<br/>data"]
        end
    end

    BootstrapAdmin --- Install
    BootstrapAdmin --- Infrastructure
    BootstrapAdmin --- TenantSetup
    BootstrapAdmin -. "superuser access" .-> TenantData

    TenantAdmin --- TenantContent
    TenantAdmin --- UseServices
    TenantUser --- UseServices
    TenantUser --- SignIn
    TenantAdmin --- SignIn
    ExternalIdP --- VerifyIdentity

    SignIn --- VerifyIdentity
    VerifyIdentity --- ResolveAccess
    ResolveAccess --- IssueToken
    IssueToken --- UseServices
    UseServices --- TenantData
    TenantContent --- TenantData

    classDef actor fill:#fff,stroke:#333,stroke-width:1.5px,color:#111
    class BootstrapAdmin,TenantAdmin,TenantUser,ExternalIdP actor
```

**Important:** The Bootstrap Admin has platform-level superuser authority and can
technically inspect, change, or remove data across tenants. Tenant membership and
authorization isolate ordinary tenant users from one another; they do not prevent the
Bootstrap Admin from reaching tenant data. The Tenant Administrator remains responsible
for managing tenant content in day-to-day operations.

## Actor Responsibilities

### User

A user signs in through JAVARA or a connected external identity provider, chooses a tenant
context with `X-Tenant-Key`, and uses authorized websites or APIs.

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

The Bootstrap Admin is not the day-to-day content administrator for every tenant. Tenant
context such as `X-Tenant-Key` should still be selected for tenant-specific administrative
actions to make their target explicit. That context does not remove the Bootstrap Admin's
underlying platform authority.

### Tenant Administrator

A Tenant Administrator manages that tenant's members, roles, content, and business data.
Their authority is scoped to their tenant; they do not administer JAVARA's underlying
infrastructure or platform-wide configuration. Each tenant remains responsible for its own
content even though all tenants may share the same JAVARA installation and database.

### External Identity Provider

The external identity provider authenticates the user and proves the external identity.
JAVARA remains responsible for account resolution, tenant membership, local roles, and
issuing its own access token.

## Understanding the Boundary

The distinction is about **what is being administered**, not simply who has the word
"admin" in their title:

| Responsibility | Bootstrap Admin (Platform) | Tenant Administrator |
| :--- | :--- | :--- |
| JAVARA engine, installation, and infrastructure | Full platform responsibility | No |
| Platform-wide configuration and tenant setup | Yes | No |
| Tenant members, roles, and business content | Can technically access and modify data across tenants; not the day-to-day content owner | Responsible within their tenant |
| Scope | The JAVARA installation | One tenant, selected through tenant context |

In short: **the Bootstrap Admin operates and controls JAVARA; each Tenant Administrator
manages the content and business activity of their own tenant.** The Bootstrap Admin's
platform privilege includes technical access across tenant boundaries, but does not make
the account the routine content administrator for every tenant.