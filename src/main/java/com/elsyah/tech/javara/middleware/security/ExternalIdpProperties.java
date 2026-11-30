package com.elsyah.tech.javara.middleware.security;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ExternalIdpProperties is a record for holding the properties for external IDP configuration.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.security.external-idp")
public record ExternalIdpProperties(
        boolean enabled,
        List<Provider> providers,
        BootstrapAdmin bootstrapAdmin) {
    public ExternalIdpProperties {
        providers = providers == null ? List.of() : List.copyOf(providers);
        bootstrapAdmin = bootstrapAdmin == null
                ? new BootstrapAdmin(false, null, null, null, null, false)
                : bootstrapAdmin;
        if (enabled && providers.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one app.security.external-idp.providers entry is required when enabled");
        }

        Set<String> ids = new HashSet<>();
        Set<String> issuers = new HashSet<>();
        for (Provider provider : providers) {
            if (!ids.add(provider.id())) {
                throw new IllegalArgumentException(
                        "External IdP provider ids must be unique");
            }
            if (!issuers.add(provider.issuerUri())) {
                throw new IllegalArgumentException(
                        "External IdP issuer URIs must be unique");
            }
        }
        if (bootstrapAdmin.enabled()) {
            String email = bootstrapAdmin.email() == null
                    ? null
                    : bootstrapAdmin.email().strip();
            if (!enabled
                    || providerOrNullFor(providers, bootstrapAdmin.issuerUri()) == null
                    || bootstrapAdmin.subject() == null
                    || bootstrapAdmin.subject().isBlank()
                    || bootstrapAdmin.subject().length() > 512
                    || email == null
                    || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                    || bootstrapAdmin.tenantKey() == null
                    || !bootstrapAdmin.tenantKey().matches("[a-z0-9][a-z0-9_-]{0,63}")) {
                throw new IllegalArgumentException(
                        "External bootstrap admin requires a configured issuer, subject, email, and valid tenant key");
            }
        }
    }

    private static Provider providerOrNullFor(List<Provider> providers, String issuer) {
        return providers.stream()
                .filter(provider -> provider.issuerUri().equals(issuer))
                .findFirst()
                .orElse(null);
    }

    public Provider requireProvider(String issuer) {
        return providers.stream()
                .filter(provider -> provider.issuerUri().equals(issuer))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "JWT issuer is not configured as a trusted external provider"));
    }

    public Provider providerOrNull(String issuer) {
        return providers.stream()
                .filter(provider -> provider.issuerUri().equals(issuer))
                .findFirst()
                .orElse(null);
    }

    public enum AuthorizationMode {
        JAVARA_ROLES,
        CLAIMS
    }

    public enum ProvisioningMode {
        ADMIN,
        INVITATION
    }

    public record BootstrapAdmin(
            boolean enabled,
            String issuerUri,
            String subject,
            String email,
            String tenantKey,
            boolean platformAdministrator) {
        public BootstrapAdmin {
            if (!enabled) {
                issuerUri = null;
                subject = null;
                email = null;
                tenantKey = null;
                platformAdministrator = false;
            } else if (email != null) {
                email = email.strip();
            }
        }
    }

    public record Provider(
            String id,
            String issuerUri,
            String jwkSetUri,
            List<String> audiences,
            AuthorizationMode authorizationMode,
            String authoritiesClaim,
            Map<String, List<String>> authorityMappings,
            String emailClaim,
            String emailVerifiedClaim,
            ProvisioningMode provisioningMode) {
        public Provider {
            if (id == null || !id.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
                throw new IllegalArgumentException(
                        "External IdP provider id must be 1 to 64 valid characters");
            }
            validateHttpsUri(issuerUri, "issuer-uri");
            if (jwkSetUri != null && !jwkSetUri.isBlank()) {
                validateHttpsUri(jwkSetUri, "jwk-set-uri");
            } else {
                jwkSetUri = null;
            }
            audiences = audiences == null ? List.of() : List.copyOf(audiences);
            if (audiences.isEmpty()
                    || audiences.stream().anyMatch(value -> value == null || value.isBlank())) {
                throw new IllegalArgumentException(
                        "Each external IdP provider must configure at least one audience");
            }
            authorizationMode = authorizationMode == null
                    ? AuthorizationMode.JAVARA_ROLES
                    : authorizationMode;
            authorityMappings = authorityMappings == null
                    ? Map.of()
                    : Map.copyOf(authorityMappings);
            if (authorizationMode == AuthorizationMode.CLAIMS) {
                if (authoritiesClaim == null || authoritiesClaim.isBlank()
                        || authorityMappings.isEmpty()) {
                    throw new IllegalArgumentException(
                            "CLAIMS authorization requires authorities-claim and explicit authority-mappings");
                }
                authorityMappings.forEach((claimValue, authorities) -> {
                    if (claimValue == null || claimValue.isBlank()
                            || authorities == null || authorities.isEmpty()
                            || authorities.stream().anyMatch(value ->
                                    value == null || !value.matches("[A-Za-z][A-Za-z0-9:_-]{0,99}"))) {
                        throw new IllegalArgumentException(
                                "External authority mappings must map non-empty claim values to valid authorities");
                    }
                });
            }
            emailClaim = emailClaim == null || emailClaim.isBlank() ? "email" : emailClaim;
            emailVerifiedClaim = emailVerifiedClaim == null || emailVerifiedClaim.isBlank()
                    ? "email_verified"
                    : emailVerifiedClaim;
            provisioningMode = provisioningMode == null
                    ? ProvisioningMode.ADMIN
                    : provisioningMode;
        }

        private static void validateHttpsUri(String value, String property) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(
                        "External IdP " + property + " is required");
            }
            URI uri;
            try {
                uri = URI.create(value);
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException(
                        "External IdP " + property + " must be a valid absolute HTTPS URI",
                        exception);
            }
            boolean localHttp = "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(uri.getHost())
                            || "127.0.0.1".equals(uri.getHost())
                            || "::1".equals(uri.getHost()));
            if ((! "https".equalsIgnoreCase(uri.getScheme()) && !localHttp)
                    || uri.getHost() == null
                    || uri.getUserInfo() != null
                    || uri.getFragment() != null) {
                throw new IllegalArgumentException(
                        "External IdP " + property + " must be an absolute HTTPS URI "
                                + "(HTTP is allowed only for localhost development)");
            }
        }

    }
}
