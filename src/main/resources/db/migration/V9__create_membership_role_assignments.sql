CREATE TABLE javara_membership_role_assignments (
    account_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    role_id UUID NOT NULL,
    assigned_by UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, tenant_id, role_id),
    CONSTRAINT fk_membership_role_assignments_membership
        FOREIGN KEY (account_id, tenant_id)
        REFERENCES javara_tenant_memberships(account_id, tenant_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_membership_role_assignments_tenant_role
        FOREIGN KEY (tenant_id, role_id)
        REFERENCES javara_tenant_roles(tenant_id, role_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_membership_role_assignments_role
    ON javara_membership_role_assignments (tenant_id, role_id);