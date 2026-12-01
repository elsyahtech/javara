ALTER TABLE javara_tenant_invitations
    ADD COLUMN identity_recovery BOOLEAN NOT NULL DEFAULT FALSE;
