# Troubleshooting

Use this index to find a playbook by symptom. Each playbook in
[`docs/troubleshoot/`](../troubleshoot/) contains the diagnosis and recovery
steps.

When adding a troubleshooting case, create its detail page in
`docs/troubleshoot/` and add a row here. Keep this page as a concise index;
do not duplicate the detailed recovery procedure.

| Area | Symptom | Troubleshooting detail |
|---|---|---|
| Installation | `make install` reports that a local port is already in use | [Resolve the port conflict](../troubleshoot/make-install-port-conflict.md) |
| Tenant setup | `make tenant-setup` reports that the HikariDataSource is closed | [Resolve the closed datasource error](../troubleshoot/tenant-setup-closed-datasource.md) |
| Invitation | Acceptance returns `ECONNREFUSED 127.0.0.1:8080` | [Resolve the connection refusal](../troubleshoot/invitation-acceptance-connection-refused.md) |
| Startup configuration | `make run` rejects SHARED mode because service authentication is enabled | [Resolve the SHARED/service-auth mismatch](../troubleshoot/shared-mode-service-auth.md) |
| Invitation | Acceptance returns `X-Tenant-Key is required` | [Resolve the tenant-header error](../troubleshoot/invitation-acceptance-tenant-header.md) |
| Login | Login returns `Invalid tenant key` | [Resolve an invalid tenant key](../troubleshoot/login-invalid-tenant-key.md) |
| Tenant setup | `make tenant-setup` reports `Tenant key already exists` | [Resolve an existing tenant key](../troubleshoot/tenant-key-already-exists.md) |
| Authentication | Registration, verification resend, or email verification returns `429 Too Many Requests` | [Recover from an authentication rate limit](../troubleshoot/authentication-rate-limit-429.md) |
