CREATE TABLE javara_refresh_credentials (
    credential_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL
        REFERENCES javara_auth_sessions(session_id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT chk_refresh_credential_expiry
        CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_credentials_session
    ON javara_refresh_credentials (session_id);

CREATE INDEX idx_refresh_credentials_active_expiry
    ON javara_refresh_credentials (expires_at)
    WHERE revoked_at IS NULL;