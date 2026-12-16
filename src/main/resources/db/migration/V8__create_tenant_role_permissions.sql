CREATE TABLE javara_tenant_role_permissions (
    role_id UUID NOT NULL
        REFERENCES javara_tenant_roles(role_id) ON DELETE CASCADE,
    permission_key VARCHAR(160) NOT NULL
        REFERENCES javara_permissions(permission_key) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id, permission_key)
);

CREATE INDEX idx_tenant_role_permissions_permission
    ON javara_tenant_role_permissions (permission_key);