# JAVARA Architecture

<p align="center">
  <img src="./javara-architecture.png" alt="High-level JAVARA logical architecture" width="700" />
</p>

## Overview

This document describes JAVARA's **logical architecture and responsibility boundaries**.
The components shown do not necessarily represent separate deployable services or
processes, and the diagram does not imply that every component is implemented in every
database branch. A component may be integrated into the same application as other
components or deployed separately when an implementation requires it. Refer to the
selected database branch's documentation for implementation details and current feature
availability.

JAVARA is organized around a shared core of application conventions and business logic.
The REST API, authentication, and web applications represent distinct responsibilities
that work with this core. Keeping these responsibilities logically clear supports
consistent integration patterns without prescribing a physical deployment topology.

The primary data store provides persistent application data, while Redis provides a
business-logic-driven cache. Cache synchronization is guided by application behavior and
domain requirements rather than treated as an independent or entirely implicit process.
This allows frequently accessed data to be served efficiently while preserving clear
ownership of business rules and predictable data flows.

## Component Breakdown

### JAVARA REST Full API

The REST Full API is the main entry point for backend application capabilities. It
handles HTTP requests and responses, API routing, request validation, application
services, and business-logic execution.

Clients use this component to interact with application resources without directly
accessing the database. Developers should keep business rules explicit and place
persistent data operations behind application services or repositories.

### JAVARA Authentication

At the high level, this responsibility is called **JAVARA Central Authentication**. The
technical instance that implements it is named **JAVARA Authentication**. It is the
logical component responsible for identity and access control. It authenticates users or
applications and issues JAVARA JWTs. On each protected request, the Child API validates
the token, resolves tenant context, checks membership status, and authorizes the requested
capability using JAVARA authorization data and the Child API's capability policy. This
logical separation does not mean that authentication must run as a separate application
or process; it may be built into the same deployable application as the REST API.

Authentication and authorization may be integrated with the REST API while remaining
separate responsibilities in the design. Any separate deployment is an implementation
choice, not a requirement implied by this architecture.

### JAVARA Web Applications

Web applications are client-facing instances that communicate with JAVARA services. They
provide user interfaces and application workflows while delegating authentication,
authorization, and backend operations to the appropriate JAVARA components.

Multiple web application instances may exist for different products or user roles.
Each instance should communicate with JAVARA through public APIs and documented contracts
instead of depending directly on internal database structures.

### JAVARA Core

The central JAVARA area represents the shared foundation for application conventions,
business-logic coordination, and database integration. The responsibility of this core is
to keep application behavior organized and maintainable across REST API, authentication,
and web application components.

Database-specific implementations should remain isolated in their respective starter
branches. This allows applications to use a consistent structure while preserving
database-specific configuration and behavior.

### Primary Database

The primary database is the system of record. It stores persistent application data such
as domain entities, user information, configuration, and business transactions.

In a `SHARED` tenancy mode, tenant data and Child API modules can use the same JAVARA
database. Tenant separation is enforced by application-level tenant context and
authorization, not by requiring a separate database for each tenant or Child API. Redis
may cache authorization data, while PostgreSQL remains authoritative.

Database access belongs in the application or persistence layer, not in clients or shared
cache logic. Before production deployment, teams should review schema design,
transactions, constraints, migrations, backup procedures, and database-specific
configuration.

### Redis Cache

Redis provides an in-memory cache for frequently accessed or computationally expensive
data. It can reduce database load and improve response time when cache usage is planned
carefully.


Cache synchronization is described as **business-logic-driven cache sync** because updates
should follow application and domain events. Cache entries should be created, updated, or
invalidated deliberately when relevant business data changes.

This architecture does not assume that Redis is the system of record. The database remains
authoritative, and cache misses or cache invalidation must not cause business data loss.