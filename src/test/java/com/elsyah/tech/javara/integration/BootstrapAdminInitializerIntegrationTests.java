package com.elsyah.tech.javara.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import com.elsyah.tech.javara.JavaraApplication;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.BootstrapAdminInitializer;
import com.elsyah.tech.javara.middleware.security.BootstrapAdminProperties;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.user.BootstrapAdminService;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@TestPropertySource(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.bootstrap-admin.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none"
})
@SpringBootTest
class BootstrapAdminInitializerIntegrationTests extends PostgresRedisTestSupport {
    private static final String BOOTSTRAP_PASSWORD_PROPERTY =
            "app.security.bootstrap-admin.password";
    private static final List<String> RESTART_INFRASTRUCTURE_PROPERTIES = List.of(
            "spring.datasource.url",
            "spring.datasource.username",
            "spring.datasource.password",
            "spring.data.redis.host",
            "spring.data.redis.port",
            "spring.data.redis.username",
            "spring.data.redis.password",
            "app.security.jwt.signing-key");

    @Autowired
    private ConfigurableApplicationContext applicationContext;

    @Autowired
    private BootstrapAdminService bootstrapAdminService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @TempDir
    private Path temporaryDirectory;

    private UUID createdAdminId;

    @Test
    void disabledBootstrapConfigurationRemainsEffectiveAcrossFileBackedRestarts()
            throws IOException {
        String email = "bootstrap-restart-" + UUID.randomUUID() + "@example.test";
        String initialPassword = "Bootstrap-Integration-" + UUID.randomUUID() + "!aA9";
        Path bootstrapConfiguration = temporaryDirectory.resolve("bootstrap-cleanup.yml");
        Files.writeString(
                bootstrapConfiguration,
                """
                app:
                  security:
                    bootstrap-admin:
                      enabled: false
                      email: "%s"
                """.formatted(email),
                StandardCharsets.UTF_8);

        bootstrapAdminService.createInitialAdmin(email, initialPassword);
        UserEntity existingAdmin = userRepository.findGlobalByEmail(email).orElseThrow();
        createdAdminId = existingAdmin.getId();
        String initialPasswordHash = existingAdmin.getPassword();
        AdminState beforeRestart = readAdminState(existingAdmin);
        String configurationContents =
                Files.readString(bootstrapConfiguration, StandardCharsets.UTF_8);

        try (ConfigurableApplicationContext firstFileBackedContext =
                startApplicationWithConfiguration(bootstrapConfiguration)) {
            assertDisabledBootstrapFileLoaded(firstFileBackedContext, email);
        }

        assertThat(Files.readString(bootstrapConfiguration, StandardCharsets.UTF_8))
                .isEqualTo(configurationContents);

        try (ConfigurableApplicationContext restartedContext =
                startApplicationWithConfiguration(bootstrapConfiguration)) {
            assertDisabledBootstrapFileLoaded(restartedContext, email);
        }

        assertThat(Files.readString(bootstrapConfiguration, StandardCharsets.UTF_8))
                .isEqualTo(configurationContents);
        UserEntity adminAfterRestart = userRepository.findGlobalByEmail(email).orElseThrow();
        assertThat(readAdminState(adminAfterRestart)).isEqualTo(beforeRestart);
        assertThat(MessageDigest.isEqual(
                        initialPasswordHash.getBytes(StandardCharsets.UTF_8),
                        adminAfterRestart.getPassword().getBytes(StandardCharsets.UTF_8)))
                .as("the existing administrator password hash remains unchanged")
                .isTrue();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM javara_users WHERE email = ?",
                        Long.class,
                        email))
                .isEqualTo(1L);
    }

    private void assertDisabledBootstrapFileLoaded(
            ConfigurableApplicationContext context,
            String bootstrapEmail) {
        assertThat(context.getEnvironment().containsProperty(BOOTSTRAP_PASSWORD_PROPERTY))
                .isFalse();
        assertThat(context.getEnvironment()
                        .getProperty("app.security.bootstrap-admin.email"))
                .isEqualTo(bootstrapEmail);
        assertThat(context.getBean(BootstrapAdminProperties.class).enabled()).isFalse();
        assertThat(context.getBean(BootstrapAdminProperties.class).password()).isNull();
        assertThat(context.getBeansOfType(BootstrapAdminInitializer.class)).isEmpty();
    }

    @AfterEach
    void cleanUpCreatedAdmin() {
        if (createdAdminId == null) {
            return;
        }

        jdbcTemplate.update(
                "DELETE FROM javara_platform_administrators WHERE user_id = ?",
                createdAdminId);
        userRepository.deleteById(createdAdminId);
        userRepository.flush();
    }

    private ConfigurableApplicationContext startApplicationWithConfiguration(
            Path bootstrapConfiguration) {
        ConfigurableEnvironment currentEnvironment =
                (ConfigurableEnvironment) applicationContext.getEnvironment();
        ConfigurableEnvironment restartedEnvironment = new StandardEnvironment();
        restartedEnvironment.getPropertySources().remove("systemProperties");
        restartedEnvironment.getPropertySources().remove("systemEnvironment");

        Map<String, Object> infrastructureProperties = new LinkedHashMap<>();
        for (String propertyName : RESTART_INFRASTRUCTURE_PROPERTIES) {
            String propertyValue = currentEnvironment.getProperty(propertyName);
            assertThat(propertyValue)
                    .as("test infrastructure property %s is available", propertyName)
                    .isNotNull();
            infrastructureProperties.put(propertyName, propertyValue);
        }
        restartedEnvironment.setActiveProfiles(currentEnvironment.getActiveProfiles());
        infrastructureProperties.put("spring.jpa.hibernate.ddl-auto", "none");
        infrastructureProperties.put("server.port", "0");
        restartedEnvironment.getPropertySources().addFirst(
                new MapPropertySource(
                        "bootstrap-restart-infrastructure-properties",
                        infrastructureProperties));

        return new SpringApplicationBuilder(JavaraApplication.class)
                .environment(restartedEnvironment)
                .web(WebApplicationType.SERVLET)
                .run("--spring.config.location=classpath:/,"
                        + bootstrapConfiguration.toUri());
    }

    private AdminState readAdminState(UserEntity admin) {
        List<String> roles = jdbcTemplate.queryForList(
                """
                SELECT role.role_key
                FROM javara_user_role_assignments assignment
                JOIN javara_user_roles role ON role.id = assignment.role_id
                WHERE assignment.user_id = ?
                ORDER BY role.role_key
                """,
                String.class,
                admin.getId());
        boolean platformAdmin = Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM javara_platform_administrators WHERE user_id = ?)",
                Boolean.class,
                admin.getId()));

        return new AdminState(
                admin.getId(),
                admin.getIsActive(),
                admin.isEmailVerified(),
                admin.isPasswordResetRequired(),
                admin.isPasswordResetSupportRequired(),
                admin.getCreatedAt(),
                admin.getUpdatedAt(),
                admin.getVersion(),
                roles,
                platformAdmin);
    }

    private record AdminState(
            UUID id,
            Boolean active,
            boolean emailVerified,
            boolean passwordResetRequired,
            boolean passwordResetSupportRequired,
            Instant createdAt,
            Instant updatedAt,
            Long version,
            List<String> roles,
            boolean platformAdmin) {}
}
