package com.elsyah.tech.javara.middleware.security;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.AuthorizationMode;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;

/**
 * ExternalIdpJwtAuthenticationConverter is a converter that transforms a JWT into a JwtAuthenticationToken.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public class ExternalIdpJwtAuthenticationConverter
        implements Converter<Jwt, JwtAuthenticationToken> {
    private final ExternalIdpProperties properties;
    private final ExternalIdentityService externalIdentityService;
    private final UserRoleService userRoleService;

    public ExternalIdpJwtAuthenticationConverter(
            ExternalIdpProperties properties,
            ExternalIdentityService externalIdentityService,
            UserRoleService userRoleService) {
        this.properties = properties;
        this.externalIdentityService = externalIdentityService;
        this.userRoleService = userRoleService;
    }

    @Override
    public JwtAuthenticationToken convert(Jwt jwt) {
        String issuer = jwt.getIssuer() == null ? null : jwt.getIssuer().toString();
        Provider provider = properties.providerOrNull(issuer);
        if (provider == null || jwt.getSubject() == null || jwt.getSubject().isBlank()) {
            throw new BadCredentialsException("External identity is not trusted");
        }
        if (jwt.hasClaim("principal_type")) {
            throw new BadCredentialsException("External user tokens cannot use service claims");
        }

        UUID userId = externalIdentityService.resolveUserId(issuer, jwt.getSubject());
        Collection<? extends GrantedAuthority> authorities =
                provider.authorizationMode() == AuthorizationMode.JAVARA_ROLES
                        ? localAuthorities(userId)
                        : mappedAuthorities(jwt, provider);
        Jwt principal = withLocalUserId(jwt, userId);
        return new JwtAuthenticationToken(principal, authorities, userId.toString());
    }

    private Collection<? extends GrantedAuthority> localAuthorities(UUID userId) {
        try {
            return userRoleService.authoritiesForUser(userId);
        } catch (org.springframework.dao.DataAccessException exception) {
            throw new AuthenticationServiceException(
                    "Current user permissions could not be resolved", exception);
        }
    }

    private static Collection<? extends GrantedAuthority> mappedAuthorities(
            Jwt jwt, Provider provider) {
        Object rawClaim = jwt.getClaims().get(provider.authoritiesClaim());
        List<String> claimValues;
        if (rawClaim instanceof String value) {
            claimValues = List.of(value.trim().split("\\s+"));
        } else if (rawClaim instanceof Collection<?> values) {
            claimValues = values.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .toList();
        } else {
            claimValues = List.of();
        }

        LinkedHashSet<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (String value : claimValues) {
            for (String authority : provider.authorityMappings()
                    .getOrDefault(value, List.of())) {
                authorities.add(new SimpleGrantedAuthority(authority));
            }
        }
        return List.copyOf(authorities);
    }

    private static Jwt withLocalUserId(Jwt jwt, UUID userId) {
        Map<String, Object> claims = new HashMap<>(jwt.getClaims());
        claims.put("javara_user_id", userId.toString());
        return Jwt.withTokenValue(jwt.getTokenValue())
                .headers(headers -> headers.putAll(jwt.getHeaders()))
                .claims(updatedClaims -> updatedClaims.putAll(claims))
                .build();
    }
}
