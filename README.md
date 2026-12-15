# JAVARA — Java REST Applications

`JAVARA` is an open-source collection of Spring-based Java REST API starters. It gives
teams a consistent foundation for backend services without hiding Java, Spring, or
database-specific behavior.

This repository is organized by database: each database implementation has its own branch
and its own technical documentation. The `main` branch is the **front door and index**:
use it to understand JAVARA, choose a database, and continue to that branch's setup guide.
The runnable application and its detailed instructions live on the database branch, not
on `main`.

The goal is to reduce repeated foundation work so teams can focus on their own business
logic, while keeping configuration and application behavior explicit.

## JAVARA at a Glance

- **Application foundation:** Java and Spring conventions for building maintainable REST
  APIs.
- **For:** Teams building Java/Spring backend services who want a repeatable application
  structure and a database-specific starting point.
- **Database-specific implementations:** Each database starter is isolated in its own
  branch, with implementation details and instructions maintained there.
- **Documented architecture:** JAVARA describes separate responsibilities for the
  application API, authentication, web clients, and shared core.
- **Multi-tenancy model:** In `SHARED` mode, one installation and primary database serve
  multiple tenants. Tenant-scoped requests identify the tenant with `X-Tenant-Key`, and
  ordinary users' membership and permissions are evaluated in that tenant's context.
- **Data and caching:** The primary database is the system of record. Redis may be used
  as an optional cache; it is not one of the seven database-specific starter branches.

The architecture bullets describe JAVARA's design. Check the selected database branch's
README and guides for the exact features and setup currently implemented there.

## What JAVARA Looks Like in Practice

Imagine an organization with a head office and several branches. They use one JAVARA
installation, while each branch's users and business data belong to a separate tenant
context. A request selects its tenant with `X-Tenant-Key`, and JAVARA evaluates the user's
membership and permissions in that context.

Responsibilities are separated:

- The **Bootstrap Admin (Platform)** has full authority over the JAVARA platform and is
  responsible for its engine, configuration, services, and infrastructure—like `root` on
  Unix-like systems or the `Administrators` group on Windows.
- Each **Tenant Administrator** manages that tenant's members, roles, content, and
  business activity. This is separate from administering the underlying JAVARA platform.

**Important access boundary:** Because the Bootstrap Admin is a platform superuser, it
can technically access and modify tenant data across the installation. Tenant isolation
and membership checks protect tenants from other tenant users; they do not make tenant
data inaccessible to the Bootstrap Admin. This is platform-level authority, not the
Bootstrap Admin's day-to-day responsibility for tenant content. See the
[multi-tenancy architecture](docs/architecture/javara-mutitenancy-architecture.md) for
details.

This is the documented architectural model. Consult the database branch documentation to
see which parts are implemented and how to configure and use them.

## Why JAVARA?

Building backend applications involves more than implementing business requirements. Developers repeatedly deal with application structure, configuration, request handling, validation, database integration, security, and operational concerns.

JAVARA aims to provide a consistent foundation for these recurring requirements, so developers can spend more time building their applications rather than repeatedly setting up the underlying infrastructure.

JAVARA is built on the Spring ecosystem, leveraging its established capabilities while introducing its own project conventions, structure, and modular approach to application development.

The goal is not to hide Java or Spring, but to make common application development workflows more consistent, practical, and maintainable.

## What JAVARA Provides

- **Consistent Application Structure** — Establishes predictable project conventions that make applications easier to navigate, maintain, and hand over between developers.
- **Integrated Application Foundation** — Provides a structured starting point for common backend application components and infrastructure.
- **Database-Specific Starters** — Maintains dedicated starter implementations for different database systems.
- **Explicit and Predictable Behavior** — Encourages clear configuration and understandable application behavior without unnecessary hidden abstractions.
- **Modular Approach** — Organizes application components and database-specific implementations to keep concerns separated and maintainable.
- **Developer Control** — Builds upon Java and Spring while allowing developers to use standard APIs and underlying technologies whenever needed.

JAVARA provides a foundation, not a replacement for Java or the Spring ecosystem. Its purpose is to reduce repetitive setup while leaving application design, business requirements, and implementation decisions under the developer's control.

## Focus on Business Logic

JAVARA handles common application setup and infrastructure so developers can spend more time implementing application-specific requirements.

The starter templates are intended to provide a practical foundation for:

- REST API development
- Application structure and conventions
- Request validation and handling
- Database integration
- Error handling
- Security configuration
- Logging and operational capabilities
- Testing and maintainability

Applications remain Java applications built on Spring. Developers can use Java standard libraries, Spring APIs, and other libraries whenever a requirement falls outside JAVARA's conventions or starter implementation.

## Design Philosophy

### Opinionated, Not Restrictive

JAVARA establishes common conventions and sensible defaults to reduce repetitive decisions without unnecessarily restricting application architecture or implementation choices.

### Explicit Over Implicit

Application configuration and behavior should remain understandable. Avoid unnecessary magic, hidden side effects, and silent fallback behavior that makes applications difficult to diagnose.

### Practical Abstractions

Abstractions should simplify recurring development tasks without obscuring the underlying Java, Spring, or database behavior.

### Modular by Design

Database implementations and application components should remain organized around clear responsibilities, making the project easier to maintain and extend.

### Maintainability Over Complexity

Prefer straightforward, readable, and maintainable implementations over unnecessary abstraction or complexity.

### Developer Control

JAVARA provides conventions and infrastructure, while developers retain control over business logic, application behavior, and the technologies used underneath.

---

## Branches & Supported Databases

JAVARA targets seven database-specific starters. PostgreSQL is the current active
implementation; the other database branches are planned. Branch names below identify the
intended database variant, not a promise that every branch is already available.

| Intended branch | Database | Type | Status |
| :--- | :--- | :--- | :--- |
| [`postgres`](https://github.com/elsyahtech/javara/tree/postgres) | PostgreSQL | Relational (SQL) | Active implementation |
| `oracle` | Oracle | Relational (SQL) | Planned |
| `sqlserver` | SQL Server | Relational (SQL) | Planned |
| `mysql` | MySQL | Relational (SQL) | Planned |
| `sqlite` | SQLite | Embedded relational (SQL) | Planned |
| `mongo` | MongoDB | Document (NoSQL) | Planned |
| `scylla` | ScyllaDB | Wide-column (NoSQL) | Planned |

Redis is an optional cache in the architecture, not one of these primary database
starters. Database-specific implementations are kept in separate branches rather than
combining all database configurations in one template.

## How to Use This Repository

### 1. Clone the Repository

```bash
git clone https://github.com/elsyahtech/javara.git
cd javara
```

### 2. Choose a Database Branch

PostgreSQL is the active implementation at this time. To try it:

```bash
git switch postgres
```

Other database variants are planned. Check this table for their status before trying to
switch to them.

### 3. Follow That Branch's Getting-Started Guide

The selected branch has its own README and technical documentation. Follow those
instructions for prerequisites, configuration, running the application, tests, and
database-specific behavior. For PostgreSQL, start with the
[branch README](https://github.com/elsyahtech/javara/blob/postgres/README.md), then follow
its [First Run guide](https://github.com/elsyahtech/javara/blob/postgres/docs/tutorial/first-run.md).

## Repository Structure

- `main` — Repository overview and database branch index.
- Database branches — Self-contained Java REST API starter implementations and
  database-specific technical documentation. PostgreSQL is in active development; the
  remaining six variants are planned.

## Technology Foundation

JAVARA starter templates use the Spring ecosystem as their underlying application foundation.

Spring provides established infrastructure and application capabilities, while JAVARA maintains its own project conventions and starter organization. This approach avoids unnecessarily reimplementing mature infrastructure and allows JAVARA to focus on providing a consistent developer experience.

Java, Spring, and database-specific APIs remain accessible to developers when direct usage is needed.

## Production Use

Starter templates provide a foundation for application development, not a guarantee of production readiness.

Before deploying an application, review and validate its configuration, security requirements, database behavior, error handling, dependencies, testing, and deployment environment.

Production readiness depends on the application implementation and deployment configuration.

## Documentation

Each database branch maintains its own README and supporting documentation for its specific implementation.

Use the architecture documents below for JAVARA's high-level concepts. For actual
configuration, supported features, setup, and testing, use the README and guides on the
database branch you intend to adopt.

- [JAVARA Architecture](docs/architecture/javara-architecture.md) — High-level overview of application components and data flow.
- [JAVARA Multi-Tenancy Architecture](docs/architecture/javara-mutitenancy-architecture.md) — Overview of shared tenancy, tenant context, and access boundaries.
- [JAVARA Single Sign-On Architecture](docs/architecture/javara-single-sign-on-architecture.md) — Explains the external identity provider, JAVARA-issued tokens, and API validation.
- [JAVARA Use Case Diagram](docs/architecture/javara-use-case-diagram.md) — Shows the actors and the distinction between platform and tenant administration.

## Contributing

Contributions, suggestions, and bug reports are welcome.

Please review the repository guidelines before submitting changes. Contributions should align with JAVARA's design philosophy, maintainability goals, and project conventions.

## License

See the [LICENSE](LICENSE) file for license information.