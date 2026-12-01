package com.elsyah.tech.javara.middleware.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.AuthorizationMode;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.tenancy.TenancyMode;
import com.elsyah.tech.javara.middleware.tenancy.TenancyProperties;

class ExternalIdpAuthenticationConfigurationTests {
    @Test
    void rejectsClaimsAuthorizationInSharedTenancy() {
        ExternalIdpProperties properties = properties(AuthorizationMode.CLAIMS);

        assertThrows(
                IllegalStateException.class,
                () -> ExternalIdpAuthenticationConfiguration.validateAuthorizationModes(
                        properties,
                        new TenancyProperties(TenancyMode.SHARED),
                        jwtProperties(TokenTransport.BEARER)));
    }

    @Test
    void permitsClaimsAuthorizationInSingleTenancy() {
        ExternalIdpProperties properties = properties(AuthorizationMode.CLAIMS);

        assertDoesNotThrow(
                () -> ExternalIdpAuthenticationConfiguration.validateAuthorizationModes(
                        properties,
                        new TenancyProperties(TenancyMode.SINGLE),
                        jwtProperties(TokenTransport.BEARER)));
    }

    @Test
    void permitsTenantAwareDatabaseAuthorizationInSharedTenancy() {
        ExternalIdpProperties properties = properties(AuthorizationMode.JAVARA_ROLES);

        assertDoesNotThrow(
                () -> ExternalIdpAuthenticationConfiguration.validateAuthorizationModes(
                        properties,
                        new TenancyProperties(TenancyMode.SHARED),
                        jwtProperties(TokenTransport.BEARER)));
    }

    @Test
    void rejectsCookieTransportForExternalIdp() {
        assertThrows(
                IllegalStateException.class,
                () -> ExternalIdpAuthenticationConfiguration.validateAuthorizationModes(
                        properties(AuthorizationMode.JAVARA_ROLES),
                        new TenancyProperties(TenancyMode.SINGLE),
                        jwtProperties(TokenTransport.COOKIE)));
    }

    @Test
    void externalIdpRequiresExplicitBearerTransportWhenJwtPropertiesDefaultToCookie() {
        JwtProperties defaults = jwtProperties(null);

        assertThrows(
                IllegalStateException.class,
                () -> ExternalIdpAuthenticationConfiguration.validateAuthorizationModes(
                        properties(AuthorizationMode.JAVARA_ROLES),
                        new TenancyProperties(TenancyMode.SINGLE),
                        defaults));
    }

    private static ExternalIdpProperties properties(AuthorizationMode mode) {
        Provider provider = new Provider(
                "test-idp",
                "https://issuer.example/tenant",
                null,
                List.of("javara-api"),
                mode,
                mode == AuthorizationMode.CLAIMS ? "roles" : null,
                mode == AuthorizationMode.CLAIMS
                        ? Map.of("admin", List.of("users:manage"))
                        : Map.of(),
                null,
                null,
                null);
        return new ExternalIdpProperties(true, List.of(provider), null);
    }

    private static JwtProperties jwtProperties(TokenTransport transport) {
        return new JwtProperties(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                transport,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }
}
