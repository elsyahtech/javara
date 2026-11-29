CREATE TABLE javara_role_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL
        REFERENCES javara_tenants(id),
    event_type VARCHAR(48) NOT NULL
        CHECK (event_type IN (
            'ROLE_CREATED',
            'ROLE_UPDATED',
            'ROLE_DELETED',
            'USER_ROLE_ASSIGNMENT_INITIALIZED',
            'USER_ROLE_ASSIGNMENT_REPLACED'
        )),
    actor_type VARCHAR(16) NOT NULL
        CHECK (actor_type IN ('USER', 'SYSTEM')),
    actor_user_id UUID,
    target_user_id UUID,
    role_key VARCHAR(64),
    before_state JSONB,
    after_state JSONB,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (
        (actor_type = 'USER' AND actor_user_id IS NOT NULL)
        OR (actor_type = 'SYSTEM' AND actor_user_id IS NULL)
    )
);

CREATE INDEX idx_role_audit_events_occurred
    ON javara_role_audit_events (occurred_at DESC, id DESC);

CREATE INDEX idx_role_audit_events_target
    ON javara_role_audit_events (target_user_id, occurred_at DESC, id DESC);

CREATE INDEX idx_role_audit_events_role
    ON javara_role_audit_events (role_key, occurred_at DESC, id DESC);

CREATE INDEX idx_role_audit_events_tenant_occurred
    ON javara_role_audit_events (tenant_id, occurred_at DESC, id DESC);
