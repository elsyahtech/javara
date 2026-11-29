ALTER TABLE javara_tenants
    ADD COLUMN identity_model VARCHAR(24) NOT NULL DEFAULT 'GLOBAL'
        CHECK (identity_model IN ('GLOBAL', 'TENANT_LOCAL')),
    ADD COLUMN registration_policy VARCHAR(32) NOT NULL DEFAULT 'ADMIN_INVITE'
        CHECK (registration_policy IN ('ADMIN_INVITE', 'SELF_SERVICE_VERIFIED'));

CREATE TABLE javara_tenant_invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL REFERENCES javara_tenants(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    role_key VARCHAR(64) NOT NULL DEFAULT 'USER'
        REFERENCES javara_user_roles(role_key) ON DELETE RESTRICT,
    invited_by UUID REFERENCES javara_users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    accepted_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    CHECK (accepted_at IS NULL OR revoked_at IS NULL)
);

CREATE INDEX idx_tenant_invitations_tenant_email
    ON javara_tenant_invitations (tenant_id, email, expires_at DESC)
    WHERE accepted_at IS NULL AND revoked_at IS NULL;

CREATE FUNCTION javara_guard_tenant_identity_model_change()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    has_tenant_data BOOLEAN;
BEGIN
    IF NEW.identity_model IS DISTINCT FROM OLD.identity_model THEN
        EXECUTE format(
            'SELECT EXISTS (SELECT 1 FROM %I.javara_tenant_memberships WHERE tenant_id = $1)
                    OR EXISTS (SELECT 1 FROM %I.javara_tenant_invitations WHERE tenant_id = $1)',
            TG_TABLE_SCHEMA,
            TG_TABLE_SCHEMA)
            INTO has_tenant_data
            USING OLD.id;
    END IF;

    IF has_tenant_data THEN
        RAISE EXCEPTION
            'Tenant identity model cannot change after memberships or invitations exist; an explicit data migration is required';
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_tenants_identity_model_immutable
    BEFORE UPDATE OF identity_model ON javara_tenants
    FOR EACH ROW
    EXECUTE FUNCTION javara_guard_tenant_identity_model_change();
