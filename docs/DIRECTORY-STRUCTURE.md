# JAVARA Directory Structure Standard

**Status:** Final  
**Audience:** JAVARA maintainers, adopters, and application developers

This document is the agreed reference for deciding where source code belongs.
Before adding or moving a class, identify its owner, responsibility, and domain.
Do not choose a location only because it is convenient or matches a task name.

## 1. Ownership boundaries

| Root | Owner | Put here |
| :--- | :--- | :--- |
| `core` | JAVARA maintainers | Framework, platform capabilities, shared APIs, security, persistence, and default configuration maintained as part of JAVARA. |
| `app` | Application/adopter developers | Product-specific business rules, use cases, APIs, persistence, and configuration. |

The Java package roots in this repository are:

```text
com.elsyah.tech.javara.core
com.elsyah.tech.javara.app
```

`core` is not a place for adopter-specific behavior. `app` is not a place to
copy or patch JAVARA internals. If an adopter maintains its application in a
separate repository, it should keep its own package namespace and depend on the
published JAVARA artifact rather than copying the `core` source.

## 2. Source directory layout

The following is the standard layout. `<domain>` is replaced with the
responsible business or platform domain, such as `identity`, `tenancy`,
`authorization`, or `orders`.

```text
src/main/java/com/elsyah/tech/javara/
├── core/
│   ├── JavaraApplication.java
│   ├── bootstrap/
│   ├── config/
│   ├── controller/
│   │   ├── <domain>/
│   │   └── error/
│   ├── entity/<domain>/
│   ├── filter/
│   ├── middleware/
│   ├── projection/<domain>/
│   ├── repository/<domain>/
│   ├── request/<domain>/
│   ├── response/
│   │   └── <domain>/
│   └── service/<domain>/
└── app/
    ├── package-info.java
    ├── controller/<domain>/
    ├── entity/<domain>/
    ├── projection/<domain>/
    ├── repository/<domain>/
    ├── request/<domain>/
    ├── response/<domain>/
    └── service/<domain>/
```

This layout describes ownership boundaries and allowed placement; empty
directories need not be created in advance. The `app` tree is the minimal
baseline for application business logic; `config`, `filter`, `middleware`, or
`bootstrap` packages are added only when the application has a concrete
responsibility for them. In the current repository, JAVARA production classes
reside in `core`. The `app` namespace is reserved for adopter/application code.

The directory path `core/service/security` corresponds to the Java package
`com.elsyah.tech.javara.core.service.security`. Keep package declarations
consistent with their source paths.

## 3. Place classes by responsibility

| Responsibility | Package location |
| :--- | :--- |
| HTTP controller and HTTP error mapping | `<root>.controller.<domain>` and `<root>.controller.error` |
| HTTP request DTO and validation | `<root>.request.<domain>` |
| HTTP response DTO | `<root>.response.<domain>` |
| Use case, business orchestration, and domain service | `<root>.service.<domain>` |
| JPA entity | `<root>.entity.<domain>` |
| Spring Data repository and persistence queries | `<root>.repository.<domain>` |
| Read-only query projection | `<root>.projection.<domain>` |
| Servlet `Filter` or `OncePerRequestFilter` | `<root>.filter` |
| Non-Servlet middleware or interceptor | `<root>.middleware` |
| Spring configuration and typed properties | `<root>.config` |
| Startup or first-run orchestration | `<root>.bootstrap` |

`<root>` is either `core` or `app`, selected by ownership. Use the domain that
owns the data or use case, not necessarily the domain named by the endpoint.
For example, login HTTP types may be in `core.controller.login`,
`core.request.login`, and `core.response.login`, while account persistence is
in `core.entity.identity` and `core.repository.identity`.

`core.response.ApiResponse` is the shared JAVARA response envelope. Use
domain-specific response DTOs for endpoint payloads; do not create duplicate
envelopes or expose JPA entities as API contracts.

The listed `app.projection` package is for read models when a query needs a
projection distinct from its entity or response DTO. It does not need to be
populated for every feature.

## 4. Dependency and behavior rules

- Controllers handle HTTP concerns and call services; they do not query
  repositories directly.
- Services implement and orchestrate use cases. They may coordinate multiple
  repositories and transactions.
- Repositories own persistence operations and queries; they do not implement
  HTTP behavior or orchestrate application use cases.
- Request/response DTOs are separate from persistence entities.
- Filters and middleware handle cross-request concerns, not domain workflows.
- JAVARA-owned behavior belongs in `core`; adopter-owned business behavior
  belongs in `app`.
- Do not add a new root, layer, or overlapping domain without design review.
- Treat changes to existing ownership boundaries as an explicit refactor and
  preserve established behavior.

The application entry point is `com.elsyah.tech.javara.core.JavaraApplication`.
Its Spring component, configuration-properties, JPA entity, and repository
scans cover both `core` and `app`. This scan setup enables application
components to participate in the runtime; it does not make `app` a place to
modify JAVARA internals.

## 5. Resources and database migrations

```text
src/main/resources/
├── application.yml
├── modules/                 # packaged defaults by concern
├── db/migration/            # Flyway versioned SQL migrations
└── META-INF/
    └── spring.factories
```

- Keep packaged defaults in `modules/`; runtime overrides belong in the
  external configuration directory (`./config/modules/`).
- Add schema changes as a new, sequential Flyway migration. Never edit a
  migration that has already been applied.
- Do not commit generated installation secrets or local runtime configuration.

## 6. Test layout

Tests follow the same ownership boundary as production code:

```text
src/test/java/com/elsyah/tech/javara/
├── core/
│   ├── <package-under-test>/
│   ├── integration/
│   └── testsupport/
└── app/
    ├── <package-under-test>/
    ├── integration/
    └── testsupport/
```

Unit tests stay beside the corresponding package path. Integration tests for
Spring wiring, databases, Redis, or cross-layer behavior go under
`<root>.integration` and use the `IntegrationTests` suffix. Put shared test
fixtures under the matching ownership root; avoid production dependencies
between `core` and `app`.

## 7. Developer acknowledgment

By adding or changing code in this repository, developers acknowledge that:

1. They have selected `core` or `app` according to ownership.
2. They have followed the layer/domain layout and dependency rules above.
3. They have added or updated focused tests for behavior changed.
4. They have reviewed any migration, configuration, or Spring scan impact.
5. They will propose a design update before introducing a new boundary or
   changing this standard.

For detailed placement rationale and examples, see
[`note/design-directory-structure.md`](./note/design-directory-structure.md).