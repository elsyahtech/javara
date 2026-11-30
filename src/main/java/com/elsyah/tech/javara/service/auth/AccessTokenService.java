package com.elsyah.tech.javara.service.auth;

import java.time.Instant;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import org.springframework.beans.factory.annotation.Autowired;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.service.user.UserRoleService;

/**
 * Service class for issuing access tokens for authenticated users.
 * 
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class AccessTokenService {
    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;
    private final Clock clock;
    private final UserRoleService userRoleService;
    private final TenantScopeService tenantScopeService;

    public AccessTokenService(JwtEncoder jwtEncoder, JwtProperties properties, Clock clock) {
        this(jwtEncoder, properties, clock, null, null);
    }

    @Autowired
    public AccessTokenService(
            JwtEncoder jwtEncoder,
            JwtProperties properties,
            Clock clock,
            UserRoleService userRoleService,
            TenantScopeService tenantScopeService) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
        this.userRoleService = userRoleService;
        this.tenantScopeService = tenantScopeService;
    }

    public String issue(UserEntity user, UUID sessionId, Instant authenticatedAt) {
        return issue(user, sessionId, authenticatedAt, List.of("pwd"));
    }

    public String issue(
            UserEntity user,
            UUID sessionId,
            Instant authenticatedAt,
            List<String> authenticationMethods) {
        Instant issuedAt = clock.instant();
        String tokenId = UUID.randomUUID().toString();
        List<String> methods = List.copyOf(authenticationMethods);
        Map<String, Object> claimSources = new LinkedHashMap<>();
        claimSources.put("sub", user.getId().toString());
        claimSources.put("email", user.getEmail());
        claimSources.put("sid", sessionId.toString());
        claimSources.put("auth_time", authenticatedAt.getEpochSecond());
        claimSources.put("amr", methods);
        claimSources.put("jti", tokenId);
        JwtClaimsSet.Builder claimBuilder = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(properties.accessTokenTtl()))
                .audience(List.of(properties.audience()))
                .subject((String) claimSources.get("sub"))
                .id(tokenId)
                .claim("sid", sessionId.toString())
                .claim("auth_time", authenticatedAt.getEpochSecond())
                .claim("amr", methods)
                .claim("email", user.getEmail());
        if (userRoleService != null) {
            String scopes = userRoleService.authoritiesForUser(user.getId()).stream()
                    .map(authority -> authority.getAuthority())
                    .filter(authority -> !authority.startsWith("ROLE_"))
                    .distinct()
                    .sorted()
                    .collect(java.util.stream.Collectors.joining(" "));
            claimSources.put("scope", scopes);
            claimBuilder.claim("scope", scopes);
        }
        if (tenantScopeService != null) {
            tenantScopeService.currentTenantId()
                    .ifPresent(tenantId -> {
                        String tenantIdClaim = tenantId.toString();
                        claimSources.put("tenant_id", tenantIdClaim);
                        claimBuilder.claim("tenant_id", tenantIdClaim);
                    });
        }
        for (Map.Entry<String, String> mapping : properties.userClaimMappings().entrySet()) {
            Object value = claimSources.get(mapping.getValue());
            if (value == null) {
                throw new IllegalStateException(
                        "Configured JWT user claim source is unavailable: " + mapping.getValue());
            }
            claimBuilder.claim(mapping.getKey(), value);
        }
        JwtClaimsSet claims = claimBuilder.build();
        JwsHeader header = properties.usesAsymmetricSigning()
                ? JwsHeader.with(SignatureAlgorithm.RS256)
                        .keyId(properties.activeKeyId())
                        .build()
                : JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
