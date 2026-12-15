# JAVARA Multi-Tenancy Architecture

<p align="center">
  <img src="./javara-multitenancy-architecture.png" alt="High-level JAVARA architecture" width="700" />
</p>

## Overview

- **Shared application model:** In `SHARED` mode, one JAVARA instance and one primary
  database serve multiple organizations or branches represented as tenants.
- **Central and branch tenants:** The Head Quarter is the central tenant, while branch
  offices are separate tenant contexts. Each tenant has its own key, display name,
  members, roles, and configuration.
- **Tenant isolation:** Tenants share the same application infrastructure, but ordinary
  tenant-scoped operations are isolated through tenant context, membership validation,
  data filtering, and authorization. This isolation protects tenants from one another; it
  does not prevent the Bootstrap Admin (Platform) superuser from accessing tenant data.
- **Tenant identification:** JAVARA identifies the tenant for login and protected API
  requests through the `X-Tenant-Key` header.
- **Identity and access:** For ordinary tenant-scoped requests, the access token identifies
  the user, while the tenant key identifies the tenant context. The user's membership and
  permissions are evaluated within that tenant. Bootstrap Admin's platform privilege is
  separate from this tenant membership check.
- **Administrator roles:** The Bootstrap Admin (Platform) has full authority over the
  JAVARA installation, including the technical ability to access and modify data across
  tenants. The Tenant Administrator manages members, roles, content, and business
  operations within their assigned tenant.
- **Tenant context and platform authority:** Tenant membership rules govern ordinary
  tenant users and administrators. Bootstrap Admin access does not depend on tenant
  membership. Tenant-specific administrative actions should still select the target
  tenant with `X-Tenant-Key`; this makes the scope explicit but is not a security boundary
  against the platform superuser.
- **Identity models:** JAVARA supports global identities that can belong to multiple
  tenants and tenant-local identities when accounts must be isolated by tenant.
- **Shared data storage:** Tenant data remains in the shared database, so tenant-scoped
  application queries and Redis operations must use tenant context consistently.
- **Authentication options:** Authentication can be provided by JAVARA's built-in
  authentication API or through an external identity provider. The external provider owns
  sign-in and account recovery, while JAVARA validates the token and evaluates tenant
  membership and local roles for ordinary tenant-scoped access.

## Platform Superuser and Tenant Data

In `SHARED` mode, tenant isolation is an application access boundary for tenant users; it
does not make tenant data inaccessible to the Bootstrap Admin. As the platform
superuser—and especially where the role controls the application infrastructure or
database—the Bootstrap Admin can technically inspect, modify, delete, or export data
across tenants.

Tenant Administrators remain responsible for their tenant's day-to-day content and
business operations. This is a distinction of responsibility, not a claim that tenant data
is technically hidden from the platform superuser. Tenant-scoped actions by the Bootstrap
Admin should be explicit and auditable. Any additional safeguards, such as approval,
time-limited elevation, or independent encryption-key control, must be implemented and
documented before being presented as existing protections.