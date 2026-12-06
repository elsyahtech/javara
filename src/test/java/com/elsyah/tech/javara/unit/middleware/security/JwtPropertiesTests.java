package com.elsyah.tech.javara.unit.middleware.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.security.TokenTransport;

class JwtPropertiesTests {
    @Test
    void defaultsToCookieTransportAndRefreshTokenRotation() {
        JwtProperties properties = new JwtProperties(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);

        assertEquals(TokenTransport.COOKIE, properties.transport());
        assertTrue(properties.refreshTokenRotationEnabled());
    }

    @Test
    void refreshTokenRotationCanBeDisabled() {
        JwtProperties properties = new JwtProperties(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                false);

        assertFalse(properties.refreshTokenRotationEnabled());
    }

    @Test
    void internalHmacKeyIsIndependentFromAsymmetricJwtSigning() {
        byte[] internalKey = new byte[32];
        String encodedInternalKey = Base64.getEncoder().encodeToString(internalKey);
        JwtProperties properties = new JwtProperties(
                null,
                encodedInternalKey,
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

        assertTrue(properties.usesAsymmetricSigning());
        assertEquals(internalKey.length, properties.secretKey().getEncoded().length);
        assertThrows(IllegalStateException.class, properties::jwtSigningSecretKey);
    }

    @Test
    void internalHmacKeyMustContainAtLeast256Bits() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[31]);

        assertThrows(IllegalArgumentException.class, () -> new JwtProperties(
                null,
                shortKey,
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                Map.of(),
                Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties(
                null,
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                Map.of(),
                Map.of("client_revision", "client_id")));
    }

    @Test
    void customClaimMappingsCannotOverrideReservedClaimsOrUseUnknownSources() {
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties(
                null,
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                Map.of("sub", "email"),
                Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties(
                null,
                TokenTransport.BEARER,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                Map.of("display_name", "roles"),
                Map.of()));
    }
}
