package com.elsyah.tech.javara.middleware.security;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.net.URI;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * JwtProperties is a record for holding JWT configuration properties.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        String signingKey,
        String internalHmacKey,
        TokenTransport transport,
        Duration accessTokenTtl,
        Duration refreshTokenTtl,
        Boolean cookieSecure,
        String cookieSameSite,
        String accessCookieName,
        String refreshCookieName,
        Boolean refreshTokenRotationEnabled,
        String issuer,
        String audience,
        String privateKeyLocation,
        String publicKeyLocation,
        String activeKeyId,
        List<VerificationKey> verificationKeys,
        Map<String, String> userClaimMappings,
        Map<String, String> serviceClaimMappings) {
    private static final Set<String> RESERVED_CLAIMS = Set.of(
            "iss", "sub", "aud", "exp", "iat", "nbf", "jti",
            "sid", "scope", "email", "tenant_id", "auth_time", "amr",
            "principal_type", "client_id", ServiceClientTokenRevision.CLAIM, "roles");
    private static final Set<String> USER_CLAIM_SOURCES = Set.of(
            "sub", "email", "tenant_id", "scope", "auth_time", "amr", "sid", "jti");
    private static final Set<String> SERVICE_CLAIM_SOURCES = Set.of(
            "sub", "client_id", "scope", "principal_type");

    @ConstructorBinding
    public JwtProperties {
        transport = transport == null ? TokenTransport.COOKIE : transport;
        accessTokenTtl = accessTokenTtl == null ? Duration.ofMinutes(15) : accessTokenTtl;
        refreshTokenTtl = refreshTokenTtl == null ? Duration.ofDays(30) : refreshTokenTtl;
        cookieSecure = cookieSecure == null ? true : cookieSecure;
        cookieSameSite = cookieSameSite == null ? "Strict" : normalizeSameSite(cookieSameSite);
        accessCookieName = accessCookieName == null ? "ACCESS_TOKEN" : accessCookieName;
        refreshCookieName = refreshCookieName == null ? "REFRESH_TOKEN" : refreshCookieName;
        refreshTokenRotationEnabled =
                refreshTokenRotationEnabled == null || refreshTokenRotationEnabled;
        issuer = issuer == null || issuer.isBlank() ? "http://localhost:8080" : issuer.strip();
        audience = audience == null || audience.isBlank() ? "javara-api" : audience.strip();
        verificationKeys = verificationKeys == null ? List.of() : List.copyOf(verificationKeys);
        userClaimMappings = validateClaimMappings(
                userClaimMappings, USER_CLAIM_SOURCES, "user");
        serviceClaimMappings = validateClaimMappings(
                serviceClaimMappings, SERVICE_CLAIM_SOURCES, "service");

        if (accessTokenTtl.isZero() || accessTokenTtl.isNegative()
                || accessTokenTtl.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException(
                    "JWT access-token-ttl must be greater than zero and at most 1 hour");
        }
        if (refreshTokenTtl.compareTo(accessTokenTtl) <= 0
                || refreshTokenTtl.compareTo(Duration.ofDays(90)) > 0) {
            throw new IllegalArgumentException(
                    "JWT refresh-token-ttl must exceed access-token-ttl and be at most 90 days");
        }
        if (!accessCookieName.matches("[A-Za-z0-9_-]+")
                || !refreshCookieName.matches("[A-Za-z0-9_-]+")
                || accessCookieName.equals(refreshCookieName)) {
            throw new IllegalArgumentException("JWT cookie names must be distinct valid HTTP token names");
        }
        if ("None".equals(cookieSameSite) && !cookieSecure) {
            throw new IllegalArgumentException(
                    "JWT cookies with SameSite=None must also set cookie-secure=true");
        }

        URI issuerUri;
        try {
            issuerUri = URI.create(issuer);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "app.security.jwt.issuer must be an absolute HTTP or HTTPS URL", exception);
        }
        if (!issuerUri.isAbsolute()
                || !("http".equalsIgnoreCase(issuerUri.getScheme())
                        || "https".equalsIgnoreCase(issuerUri.getScheme()))
                || issuerUri.getHost() == null
                || issuerUri.getQuery() != null
                || issuerUri.getFragment() != null
                || issuerUri.getUserInfo() != null) {
            throw new IllegalArgumentException(
                    "app.security.jwt.issuer must be an absolute HTTP or HTTPS URL");
        }
        if (audience.length() > 200 || audience.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException(
                    "app.security.jwt.audience must be a non-empty audience identifier");
        }

        boolean hasPrivateKey = privateKeyLocation != null && !privateKeyLocation.isBlank();
        boolean hasPublicKey = publicKeyLocation != null && !publicKeyLocation.isBlank();
        if (hasPrivateKey != hasPublicKey) {
            throw new IllegalArgumentException(
                    "JWT private-key-location and public-key-location must be configured together");
        }
        if (hasPrivateKey && (signingKey != null && !signingKey.isBlank())) {
            throw new IllegalArgumentException(
                    "Configure asymmetric JWT keys or the legacy HMAC signing-key, not both");
        }
        if (hasPrivateKey) {
            if (activeKeyId == null || !activeKeyId.matches("[A-Za-z0-9._-]{1,64}")) {
                throw new IllegalArgumentException(
                        "JWT active-key-id must contain 1 to 64 valid characters");
            }
        } else if (activeKeyId != null && !activeKeyId.isBlank()) {
            throw new IllegalArgumentException(
                    "JWT active-key-id requires asymmetric signing key locations");
        }

        HashSet<String> keyIds = new HashSet<>();
        if (hasPrivateKey) {
            keyIds.add(activeKeyId);
        }
        for (VerificationKey verificationKey : verificationKeys) {
            if (verificationKey == null
                    || verificationKey.keyId() == null
                    || !verificationKey.keyId().matches("[A-Za-z0-9._-]{1,64}")
                    || verificationKey.publicKeyLocation() == null
                    || verificationKey.publicKeyLocation().isBlank()
                    || !keyIds.add(verificationKey.keyId())) {
                throw new IllegalArgumentException(
                        "JWT verification keys must have unique valid key ids and public key locations");
            }
        }

        if (signingKey == null || signingKey.isBlank()) {
            signingKey = null;
        } else if (!hasPrivateKey) {
            validateHmacKey(signingKey, "app.security.jwt.signing-key");
        }
        if (internalHmacKey == null || internalHmacKey.isBlank()) {
            internalHmacKey = null;
        } else {
            validateHmacKey(internalHmacKey, "app.security.jwt.internal-hmac-key");
        }
    }

    public JwtProperties(
            String signingKey,
            TokenTransport transport,
            Duration accessTokenTtl,
            Duration refreshTokenTtl,
            Boolean cookieSecure,
            String cookieSameSite,
            String accessCookieName,
            String refreshCookieName,
            Boolean refreshTokenRotationEnabled) {
        this(
                signingKey,
                null,
                transport,
                accessTokenTtl,
                refreshTokenTtl,
                cookieSecure,
                cookieSameSite,
                accessCookieName,
                refreshCookieName,
                refreshTokenRotationEnabled,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                Map.of(),
                Map.of());
    }

    public JwtProperties(
            String signingKey,
            TokenTransport transport,
            Duration accessTokenTtl,
            Duration refreshTokenTtl,
            Boolean cookieSecure,
            String cookieSameSite,
            String accessCookieName,
            String refreshCookieName,
            Boolean refreshTokenRotationEnabled,
            String issuer,
            String audience,
            String privateKeyLocation,
            String publicKeyLocation,
            String activeKeyId,
            List<VerificationKey> verificationKeys,
            Map<String, String> userClaimMappings,
            Map<String, String> serviceClaimMappings) {
        this(
                signingKey,
                null,
                transport,
                accessTokenTtl,
                refreshTokenTtl,
                cookieSecure,
                cookieSameSite,
                accessCookieName,
                refreshCookieName,
                refreshTokenRotationEnabled,
                issuer,
                audience,
                privateKeyLocation,
                publicKeyLocation,
                activeKeyId,
                verificationKeys,
                userClaimMappings,
                serviceClaimMappings);
    }

    public JwtProperties(
            String signingKey,
            TokenTransport transport,
            Duration accessTokenTtl,
            Duration refreshTokenTtl,
            Boolean cookieSecure,
            String cookieSameSite,
            String accessCookieName,
            String refreshCookieName,
            Boolean refreshTokenRotationEnabled,
            String issuer,
            String audience,
            String privateKeyLocation,
            String publicKeyLocation,
            String activeKeyId,
            List<VerificationKey> verificationKeys) {
        this(
                signingKey,
                null,
                transport,
                accessTokenTtl,
                refreshTokenTtl,
                cookieSecure,
                cookieSameSite,
                accessCookieName,
                refreshCookieName,
                refreshTokenRotationEnabled,
                issuer,
                audience,
                privateKeyLocation,
                publicKeyLocation,
                activeKeyId,
                verificationKeys,
                Map.of(),
                Map.of());
    }

    public SecretKey secretKey() {
        String key = internalHmacKey == null ? signingKey : internalHmacKey;
        if (key == null) {
            throw new IllegalStateException(
                    "app.security.jwt.internal-hmac-key is required for internal HMAC operations");
        }
        return new SecretKeySpec(Base64.getDecoder().decode(key), "HmacSHA256");
    }

    public SecretKey jwtSigningSecretKey() {
        if (signingKey == null) {
            throw new IllegalStateException(
                    "app.security.jwt.signing-key is required for HMAC JWT issuance");
        }
        return new SecretKeySpec(Base64.getDecoder().decode(signingKey), "HmacSHA256");
    }

    public boolean hasSigningKey() {
        return signingKey != null;
    }

    public boolean hasInternalHmacKey() {
        return internalHmacKey != null || signingKey != null;
    }

    public boolean usesAsymmetricSigning() {
        return privateKeyLocation != null && !privateKeyLocation.isBlank();
    }

    private static void validateHmacKey(String value, String propertyName) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(propertyName + " must be valid base64", exception);
        }
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException(propertyName + " must decode to at least 32 bytes");
        }
    }

    public record VerificationKey(String keyId, String publicKeyLocation) {}

    private static Map<String, String> validateClaimMappings(
            Map<String, String> mappings,
            Set<String> allowedSources,
            String tokenType) {
        if (mappings == null || mappings.isEmpty()) {
            return Map.of();
        }
        Map<String, String> validated = new java.util.LinkedHashMap<>();
        mappings.forEach((claim, source) -> {
            if (claim == null
                    || !claim.matches("[A-Za-z][A-Za-z0-9._-]{0,127}")
                    || RESERVED_CLAIMS.contains(claim)
                    || source == null
                    || !allowedSources.contains(source)) {
                throw new IllegalArgumentException(
                        "JWT " + tokenType + " claim mappings require a non-reserved claim name "
                                + "and an allowed source");
            }
            validated.put(claim, source);
        });
        return Map.copyOf(validated);
    }

    private static String normalizeSameSite(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "strict" -> "Strict";
            case "lax" -> "Lax";
            case "none" -> "None";
            default -> throw new IllegalArgumentException(
                    "JWT cookie-same-site must be Strict, Lax, or None");
        };
    }
}
