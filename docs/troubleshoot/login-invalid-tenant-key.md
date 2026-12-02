# Login returns `Invalid tenant key`

Use the tenant's `tenant_key` value in `X-Tenant-Key`, not its display name or
UUID. For example, if the database row is `tenant_key = 'unique'` and
`display_name = 'Elsyah'`, send `X-Tenant-Key: unique`. Tenant keys must be
lowercase and may contain letters, numbers, underscores, or hyphens.
