package com.elsyah.tech.javara.middleware.security;

import java.text.ParseException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.nimbusds.jwt.SignedJWT;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * ExternalIdpJwtDecoderConfiguration is a configuration class for setting up the JWT decoder for external IDP authentication.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.security.external-idp",
        name = "enabled",
        havingValue = "true")
@ConditionalOnProperty(
        prefix = "app.features",
        name = "resource-server",
        havingValue = "true",
        matchIfMissing = true)
public class ExternalIdpJwtDecoderConfiguration {
    @Bean
    @Primary
    public JwtDecoder externalIdpJwtDecoder(ExternalIdpProperties properties) {
        Map<String, ConfiguredDecoder> configuredDecoders = new LinkedHashMap<>();
        for (ExternalIdpProperties.Provider provider : properties.providers()) {
            configuredDecoders.put(
                    provider.issuerUri(),
                    new ConfiguredDecoder(provider, createDecoder(provider)));
        }

        return rawToken -> {
            String issuer = readUnverifiedIssuer(rawToken);
            ConfiguredDecoder configured = configuredDecoders.get(issuer);
            if (configured == null) {
                throw new BadJwtException("JWT issuer is not trusted");
            }
            Jwt jwt = configured.decoder().decode(rawToken);
            if (jwt.getSubject() == null || jwt.getSubject().isBlank()) {
                throw new BadJwtException("JWT subject is required");
            }
            if (jwt.getExpiresAt() == null) {
                throw new BadJwtException("JWT expiry is required");
            }
            if (jwt.getAudience().stream()
                    .noneMatch(configured.provider().audiences()::contains)) {
                throw new BadJwtException("JWT audience is not allowed");
            }
            return jwt;
        };
    }

    private static JwtDecoder createDecoder(ExternalIdpProperties.Provider provider) {
        JwtDecoder delegate;
        if (provider.jwkSetUri() != null) {
            NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder
                    .withJwkSetUri(provider.jwkSetUri())
                    .jwsAlgorithm(SignatureAlgorithm.RS256)
                    .build();
            nimbusDecoder.setJwtValidator(
                    JwtValidators.createDefaultWithIssuer(provider.issuerUri()));
            delegate = nimbusDecoder;
        } else {
            delegate = JwtDecoders.fromIssuerLocation(provider.issuerUri());
        }

        return rawToken -> {
            Jwt jwt = delegate.decode(rawToken);
            if (jwt.getIssuer() == null
                    || !provider.issuerUri().equals(jwt.getIssuer().toString())) {
                throw new BadJwtException("JWT issuer is not allowed");
            }
            return jwt;
        };
    }

    private static String readUnverifiedIssuer(String rawToken) {
        try {
            String issuer = SignedJWT.parse(rawToken).getJWTClaimsSet().getIssuer();
            if (issuer == null || issuer.isBlank()) {
                throw new BadJwtException("JWT issuer is required");
            }
            return issuer;
        } catch (ParseException exception) {
            throw new BadJwtException("JWT format is invalid", exception);
        }
    }

    private record ConfiguredDecoder(
            ExternalIdpProperties.Provider provider,
            JwtDecoder decoder) {}
}
