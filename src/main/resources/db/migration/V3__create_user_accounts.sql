CREATE TABLE javara_user_accounts (
    account_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(255),
    identity_tenant_id UUID
        REFERENCES javara_tenants(tenant_id) ON DELETE RESTRICT,
    preferred_time_zone VARCHAR(64),
    authentication_source VARCHAR(16) NOT NULL
        CHECK (authentication_source IN ('LOCAL', 'EXTERNAL')),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DISABLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at TIMESTAMPTZ,
    CONSTRAINT chk_user_account_authentication_credential
        CHECK (password_hash IS NOT NULL OR authentication_source = 'EXTERNAL')
);

CREATE UNIQUE INDEX uq_user_accounts_global_email_not_deleted
    ON javara_user_accounts (LOWER(email))
    WHERE identity_tenant_id IS NULL AND deleted_at IS NULL;

CREATE UNIQUE INDEX uq_user_accounts_tenant_email_not_deleted
    ON javara_user_accounts (identity_tenant_id, LOWER(email))
    WHERE identity_tenant_id IS NOT NULL AND deleted_at IS NULL;

CREATE INDEX idx_user_accounts_identity_tenant
    ON javara_user_accounts (identity_tenant_id)
    WHERE identity_tenant_id IS NOT NULL;