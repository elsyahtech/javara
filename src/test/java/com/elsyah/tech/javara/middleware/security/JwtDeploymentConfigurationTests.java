package com.elsyah.tech.javara.middleware.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.mock.env.MockEnvironment;

class JwtDeploymentConfigurationTests {
    private final JwtDeploymentConfiguration configuration =
            new JwtDeploymentConfiguration();

    @Test
    void builtInAuthenticationRequiresAnInternalHmacKey() {
        JwtProperties properties = rsaProperties(null);

        assertThrows(
                IllegalStateException.class,
                () -> configuration.validateJwtDeployment(properties, new MockEnvironment())
                        .run(new DefaultApplicationArguments()));
    }

    @Test
    void externalAuthenticationDoesNotRequireTheLocalInternalHmacKey() {
        JwtProperties properties = rsaProperties(null);
        MockEnvironment environment = new MockEnvironment()
                .withProperty("app.features.auth-api", "false");

        assertDoesNotThrow(() -> configuration
                .validateJwtDeployment(properties, environment)
                .run(new DefaultApplicationArguments()));
    }

    private static JwtProperties rsaProperties(String internalHmacKey) {
        return new JwtProperties(
                null,
                internalHmacKey,
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "http://localhost:8080",
                "javara-api",
                "file:./config/security/jwt-private.pem",
                "file:./config/security/jwt-public.pem",
                "test-key",
                List.of(),
                Map.of(),
                Map.of());
    }
}
