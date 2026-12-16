CREATE TABLE javara_tenant_invitations (
    invitation_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL
        REFERENCES javara_tenants(tenant_id) ON DELETE CASCADE,
    role_id UUID NOT NULL,
    invited_by UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE RESTRICT,
    invited_email VARCHAR(320) NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT fk_tenant_invitations_tenant_role
        FOREIGN KEY (tenant_id, role_id)
        REFERENCES javara_tenant_roles(tenant_id, role_id)
        ON DELETE RESTRICT,
    CONSTRAINT chk_tenant_invitation_terminal_state
        CHECK (accepted_at IS NULL OR revoked_at IS NULL)
);

CREATE INDEX idx_tenant_invitations_pending
    ON javara_tenant_invitations (tenant_id, invited_email, expires_at)
    WHERE accepted_at IS NULL AND revoked_at IS NULL;