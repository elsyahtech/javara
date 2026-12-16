CREATE TABLE javara_external_identities (
    external_identity_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    issuer VARCHAR(1024) NOT NULL,
    subject VARCHAR(512) NOT NULL,
    account_id UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE CASCADE,
    tenant_id UUID
        REFERENCES javara_tenants(tenant_id) ON DELETE CASCADE,
    linked_by UUID NOT NULL
        REFERENCES javara_user_accounts(account_id) ON DELETE RESTRICT,
    linked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT chk_external_identity_issuer_nonempty
        CHECK (LENGTH(BTRIM(issuer)) > 0),
    CONSTRAINT chk_external_identity_subject_nonempty
        CHECK (LENGTH(BTRIM(subject)) > 0)
);

CREATE UNIQUE INDEX uq_external_identities_global_active
    ON javara_external_identities (issuer, subject)
    WHERE tenant_id IS NULL AND revoked_at IS NULL;

CREATE UNIQUE INDEX uq_external_identities_tenant_active
    ON javara_external_identities (issuer, subject, tenant_id)
    WHERE tenant_id IS NOT NULL AND revoked_at IS NULL;

CREATE INDEX idx_external_identities_account_scope
    ON javara_external_identities (account_id, tenant_id);