# JAVARA Guide

This guide explains the main decisions needed to run and adopt JAVARA. You do
not need to run a database or Redis before starting: the local installer can
create temporary development services with Docker.
For a code-based map of implemented capabilities and their documentation and
tests, see the [Feature catalog](../FEATURE-CATALOG.md).

## Recommended reading order

1. [Getting started](getting-started.md) — install prerequisites, start the
   API, and create the first administrator.
2. [Shared-mode tenant onboarding](shared-tenant-onboarding.md) — create the
   first tenant, accept its invitation, and understand tenant/platform roles.
3. [Configuration index](configuration.md) — find the focused guide for each
   configuration area, including
   [External IdP integration](external-idp-integration.md),
   [JWT and sessions](jwt-and-sessions.md), and
   [network security](network-security.md).
4. [Database migrations and seed data](database-migrations-and-seeding.md) —
   add schema changes and optional development examples safely.
5. [Service-to-service authentication](service-authentication.md) — provision
   OAuth client credentials, request service tokens, and authorize scopes.
6. [Child API JWT integration](jwt-integration.md) — configure a downstream API
   to validate JAVARA tokens with JWKS and enforce scopes.
7. [API and access rules](api-usage.md) — understand endpoints, permissions,
   responses, and errors before connecting a client.
8. [Development and testing](development-and-testing.md) — build the project,
   run tests, and configure isolated integration-test services.
9. [Troubleshooting](troubleshooting.md) — find the symptom index for common
   setup and runtime failures and follow its linked recovery playbook.
10. [Production and business adoption](production-and-adoption.md) — check
   whether the current feature set fits your use case and what must be added
   before production.
11. [Optional database backups](getting-started.md#optional-database-backups) —
   configure scheduled database dumps and expired refresh-token cleanup.

## Who this guide is for

- **API users** integrating a web, mobile, or server-side client.
- **Developers** setting up JAVARA locally or changing its configuration.
- **Teams evaluating JAVARA** as a foundation for a business application.

The [tutorials](../tutorial/README.md) include an end-to-end flow from a clean
clone to authenticated API calls, plus a browser-cookie workflow.
