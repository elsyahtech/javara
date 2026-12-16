CREATE TABLE javara_tenant_roles (
    role_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL
        REFERENCES javara_tenants(tenant_id) ON DELETE CASCADE,
    role_key VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'DISABLED', 'DELETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_tenant_roles_tenant_role_key UNIQUE (tenant_id, role_key),
    CONSTRAINT uq_tenant_roles_tenant_role_id UNIQUE (tenant_id, role_id)
);

CREATE INDEX idx_tenant_roles_tenant_status
    ON javara_tenant_roles (tenant_id, status);