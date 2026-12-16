CREATE TABLE javara_auth_sessions (
    session_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE CASCADE,
    authenticated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_activity_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    authentication_context TEXT NOT NULL,
    CONSTRAINT chk_auth_session_expiry
        CHECK (expires_at > authenticated_at),
    CONSTRAINT chk_auth_session_activity
        CHECK (last_activity_at >= authenticated_at)
);

CREATE INDEX idx_auth_sessions_account
    ON javara_auth_sessions (account_id, authenticated_at DESC);

CREATE INDEX idx_auth_sessions_active_expiry
    ON javara_auth_sessions (expires_at)
    WHERE revoked_at IS NULL;