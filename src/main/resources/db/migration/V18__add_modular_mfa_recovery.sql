ALTER TABLE javara_users
    ADD COLUMN mfa_recovery_required BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE javara_mfa_recovery_tokens (
    id UUID NOT NULL PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES javara_users(id) ON DELETE CASCADE,
    authorized_by UUID REFERENCES javara_users(id) ON DELETE SET NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    support_case_reference VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ
);

CREATE INDEX idx_mfa_recovery_tokens_user_id
    ON javara_mfa_recovery_tokens (user_id);

CREATE TABLE javara_admin_mfa_recovery_audit (
    id UUID NOT NULL PRIMARY KEY,
    actor_user_id UUID REFERENCES javara_users(id) ON DELETE SET NULL,
    target_user_id UUID NOT NULL REFERENCES javara_users(id) ON DELETE CASCADE,
    action VARCHAR(32) NOT NULL
        CONSTRAINT chk_admin_mfa_recovery_audit_action
        CHECK (action IN (
            'ADMIN_RESET',
            'EMAIL_LINK_AUTHORIZED',
            'EMAIL_LINK_COMPLETED'
        )),
    support_case_reference VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_admin_mfa_recovery_audit_target_created
    ON javara_admin_mfa_recovery_audit (target_user_id, created_at DESC);

INSERT INTO javara_permissions (permission_key, description)
VALUES ('mfa-recovery:manage', 'Authorize administrative multi-factor recovery');

INSERT INTO javara_user_role_details (role_id, permission_key)
SELECT role.id, 'mfa-recovery:manage'
FROM javara_user_roles role
WHERE role.role_key = 'ADMIN'
  AND role.deleted_at IS NULL;
