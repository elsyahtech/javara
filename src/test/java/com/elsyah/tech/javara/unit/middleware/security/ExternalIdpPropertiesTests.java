package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.AuthorizationMode;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.ProvisioningMode;

class ExternalIdpPropertiesTests {
    @Test
    void defaultsToExplicitLocalAuthorizationAndAdminProvisioning() {
        Provider provider = provider(null, null, null, null);
        ExternalIdpProperties properties = new ExternalIdpProperties(
                true, List.of(provider), null);

        assertThat(provider.authorizationMode()).isEqualTo(AuthorizationMode.JAVARA_ROLES);
        assertThat(provider.provisioningMode()).isEqualTo(ProvisioningMode.ADMIN);
        assertThat(properties.bootstrapAdmin().enabled()).isFalse();
    }

    @Test
    void rejectsDuplicateIssuerAndNonHttpsProviderEndpoints() {
        Provider first = provider("idp", "https://issuer.example/tenant", null, null);
        Provider duplicate = provider("idp-2", "https://issuer.example/tenant", null, null);

        assertThrows(
                IllegalArgumentException.class,
                () -> new ExternalIdpProperties(true, List.of(first, duplicate), null));
        assertThrows(
                IllegalArgumentException.class,
                () -> provider("idp", "http://issuer.example/tenant", null, null));
    }

    @Test
    void requiresExplicitClaimAndAuthorityMappingsForClaimsAuthorization() {
        assertThrows(
                IllegalArgumentException.class,
                () -> provider(
                        "idp",
                        "https://issuer.example/tenant",
                        AuthorizationMode.CLAIMS,
                        null));

        Provider configured = provider(
                "idp",
                "https://issuer.example/tenant",
                AuthorizationMode.CLAIMS,
                Map.of("javara-admin", List.of("users:manage")));
        assertThat(configured.authorityMappings())
                .containsEntry("javara-admin", List.of("users:manage"));
    }

    private static Provider provider(
            String id,
            String issuer,
            AuthorizationMode authorizationMode,
            Map<String, List<String>> authorityMappings) {
        return new Provider(
                id == null ? "test-idp" : id,
                issuer == null ? "https://issuer.example/tenant" : issuer,
                null,
                List.of("javara-api"),
                authorizationMode,
                authorizationMode == AuthorizationMode.CLAIMS ? "roles" : null,
                authorityMappings,
                null,
                null,
                null);
    }
}
