package com.elsyah.tech.javara.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.middleware.security.RoleDeletionProperties;
import com.elsyah.tech.javara.middleware.security.RoleDeletionProperties.DeletionMode;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.security.roles.deletion-mode=SOFT"
})
class SoftRoleDeletionConfigurationIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RoleDeletionProperties roleDeletionProperties;

    @Autowired
    private UserRoleService userRoleService;

    @Test
    @Transactional
    void springBindsSoftModeAndInjectsItIntoRoleDeletionService() {
        assertEquals(DeletionMode.SOFT, roleDeletionProperties.deletionMode());

        String roleKey = "CONFIG_SOFT_" + UUID.randomUUID().toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
        UUID roleId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_roles (id, role_key, display_name)
                VALUES (?, ?, 'Soft configuration test')
                """,
                roleId,
                roleKey);
        jdbcTemplate.update(
                """
                INSERT INTO javara_user_role_details (role_id, permission_key)
                VALUES (?, 'auth:self')
                """,
                roleId);

        userRoleService.deleteRole(roleKey, null);

        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM javara_user_roles
                        WHERE role_key = ?
                          AND active = FALSE
                          AND deleted_at IS NOT NULL
                          AND deleted_by IS NULL
                        """,
                        Integer.class,
                        roleKey));
    }
}
