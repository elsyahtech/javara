CREATE TABLE javara_platform_activity_events (
    event_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_account_id UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE RESTRICT,
    action VARCHAR(160) NOT NULL,
    target_type VARCHAR(160) NOT NULL,
    target_id VARCHAR(255) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata JSONB
);

CREATE INDEX idx_platform_activity_events_occurred
    ON javara_platform_activity_events (occurred_at DESC, event_id DESC);

CREATE INDEX idx_platform_activity_events_actor
    ON javara_platform_activity_events (actor_account_id, occurred_at DESC);