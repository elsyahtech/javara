ALTER TABLE javara_users
    ALTER COLUMN password DROP NOT NULL,
    ADD COLUMN authentication_source VARCHAR(16) NOT NULL DEFAULT 'LOCAL'
        CHECK (authentication_source IN ('LOCAL', 'EXTERNAL')),
    ADD CONSTRAINT chk_user_authentication_source_credentials
        CHECK (
            (authentication_source = 'LOCAL' AND password IS NOT NULL)
            OR (authentication_source = 'EXTERNAL' AND password IS NULL)
        );

CREATE TABLE javara_external_identities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    issuer_uri VARCHAR(1024) NOT NULL,
    subject VARCHAR(512) NOT NULL,
    tenant_id UUID REFERENCES javara_tenants(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES javara_users(id) ON DELETE CASCADE,
    linked_by UUID REFERENCES javara_users(id) ON DELETE SET NULL,
    linked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMPTZ,
    CHECK (length(issuer_uri) > 0),
    CHECK (length(subject) > 0)
);

CREATE UNIQUE INDEX uq_external_identity_global
    ON javara_external_identities (issuer_uri, subject)
    WHERE tenant_id IS NULL AND revoked_at IS NULL;

CREATE UNIQUE INDEX uq_external_identity_tenant
    ON javara_external_identities (issuer_uri, subject, tenant_id)
    WHERE tenant_id IS NOT NULL AND revoked_at IS NULL;

CREATE INDEX idx_external_identity_user
    ON javara_external_identities (user_id, tenant_id);

CREATE TABLE javara_external_identity_bootstrap (
    bootstrap_key VARCHAR(64) PRIMARY KEY,
    completed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE javara_tenant_invitations
    ADD COLUMN external_issuer_uri VARCHAR(1024),
    ADD COLUMN target_user_id UUID REFERENCES javara_users(id) ON DELETE CASCADE;

ALTER TABLE javara_role_audit_events
    DROP CONSTRAINT javara_role_audit_events_event_type_check,
    ADD CONSTRAINT chk_role_audit_event_type
        CHECK (event_type IN (
            'ROLE_CREATED',
            'ROLE_UPDATED',
            'ROLE_DELETED',
            'USER_ROLE_ASSIGNMENT_INITIALIZED',
            'USER_ROLE_ASSIGNMENT_REPLACED',
            'EXTERNAL_IDENTITY_LINKED',
            'EXTERNAL_IDENTITY_REVOKED'
        ));
