CREATE TABLE javara_platform_administrators (
    account_id UUID PRIMARY KEY
        REFERENCES javara_user_accounts(account_id) ON DELETE CASCADE,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'REVOKED')),
    granted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    granted_by UUID
        REFERENCES javara_user_accounts(account_id) ON DELETE RESTRICT
);

CREATE INDEX idx_platform_administrators_status
    ON javara_platform_administrators (status);