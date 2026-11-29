CREATE TABLE javara_platform_administrators (
    user_id UUID PRIMARY KEY REFERENCES javara_users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO javara_permissions (permission_key, description)
VALUES ('roles:assign', 'Assign roles to users within a tenant');

DELETE FROM javara_user_role_details
WHERE permission_key = 'roles:manage';

DELETE FROM javara_permissions
WHERE permission_key = 'roles:manage';

INSERT INTO javara_user_role_details (role_id, permission_key)
SELECT role.id, 'roles:assign'
FROM javara_user_roles role
WHERE role.role_key = 'ADMIN';

INSERT INTO javara_user_roles (role_key, display_name, description, system_managed)
VALUES (
    'TENANT_ADMIN',
    'Tenant administrator',
    'Manage members and role assignments within one tenant',
    TRUE
);

INSERT INTO javara_user_role_details (role_id, permission_key)
SELECT role.id, permission.permission_key
FROM javara_user_roles role
JOIN javara_permissions permission
  ON permission.permission_key IN ('auth:self', 'users:read', 'users:manage', 'roles:assign')
WHERE role.role_key = 'TENANT_ADMIN';
