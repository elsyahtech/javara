CREATE TABLE javara_tenant_memberships (
    account_id UUID NOT NULL,
    tenant_id UUID NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, tenant_id),
    CONSTRAINT fk_tenant_memberships_account
        FOREIGN KEY (account_id)
        REFERENCES javara_user_accounts(account_id) ON DELETE CASCADE,
    CONSTRAINT fk_tenant_memberships_tenant
        FOREIGN KEY (tenant_id)
        REFERENCES javara_tenants(tenant_id) ON DELETE CASCADE
);

ALTER TABLE javara_user_accounts
    ADD CONSTRAINT fk_user_accounts_local_identity_membership
        FOREIGN KEY (account_id, identity_tenant_id)
        REFERENCES javara_tenant_memberships(account_id, tenant_id)
        DEFERRABLE INITIALLY DEFERRED;

CREATE INDEX idx_tenant_memberships_tenant_status
    ON javara_tenant_memberships (tenant_id, status);