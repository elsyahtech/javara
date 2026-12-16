CREATE TABLE javara_tenants (
    tenant_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_key VARCHAR(64) NOT NULL UNIQUE,
    display_name VARCHAR(160) NOT NULL,
    time_zone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    identity_model VARCHAR(24) NOT NULL DEFAULT 'GLOBAL'
        CHECK (identity_model IN ('GLOBAL', 'TENANT_LOCAL')),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);