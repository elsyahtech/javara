ALTER TABLE javara_user_roles
    ADD COLUMN deleted_at TIMESTAMPTZ,
    ADD COLUMN deleted_by UUID REFERENCES javara_users(id) ON DELETE SET NULL;
