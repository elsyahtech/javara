CREATE TABLE javara_tenant_membership_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES javara_tenants(id),
    event_type VARCHAR(32) NOT NULL
        CHECK (event_type IN ('MEMBERSHIP_SUSPENDED', 'MEMBERSHIP_REACTIVATED')),
    actor_user_id UUID NOT NULL,
    target_user_id UUID NOT NULL,
    before_state JSONB NOT NULL,
    after_state JSONB NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_tenant_membership_audit_tenant_occurred
    ON javara_tenant_membership_audit_events (tenant_id, occurred_at DESC, id DESC);
