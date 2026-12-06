package com.elsyah.tech.javara.middleware.security;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import com.elsyah.tech.javara.service.auth.SessionTokenValidator;

/**
 * JwtTokenConfiguration is a configuration class for setting up JWT token encoding and decoding.
 * 
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration
@ConditionalOnProperty(
        prefix = "app.features",
        name = "resource-server",
        havingValue = "true",
        matchIfMissing = true)
@EnableConfigurationProperties({
    JwtProperties.class,
    SessionProperties.class
})
public class JwtTokenConfiguration {
    @Bean
    @ConditionalOnProperty(
            prefix = "app.security.external-idp",
            name = "enabled",
            havingValue = "false",
            matchIfMissing = true)
    public JwtEncoder jwtEncoder(
            JwtProperties properties,
            ObjectProvider<JwtKeyMaterial> keyMaterialProvider) {
        JwtKeyMaterial keyMaterial = keyMaterialProvider.getIfAvailable();
        if (keyMaterial != null) {
            return new NimbusJwtEncoder(keyMaterial.jwkSource());
        }
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.jwtSigningSecretKey()));
    }

    public JwtEncoder jwtEncoder(JwtProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(properties.jwtSigningSecretKey()));
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "app.security.external-idp",
            name = "enabled",
            havingValue = "false",
            matchIfMissing = true)
    public JwtDecoder jwtDecoder(
            JwtProperties properties,
            ObjectProvider<RegisteredClientRepository> registeredClientRepositories,
            ObjectProvider<ServiceAuthProperties> serviceAuthProperties,
            SessionTokenValidator sessionTokenValidator,
            ObjectProvider<JwtKeyMaterial> keyMaterialProvider,
            Clock clock) {
        return createJwtDecoder(
                properties,
                registeredClientRepositories::getIfAvailable,
                serviceAuthProperties::getIfAvailable,
                sessionTokenValidator::isActive,
                keyMaterialProvider.getIfAvailable(),
                clock);
    }

    public JwtDecoder jwtDecoder(JwtProperties properties) {
        return jwtDecoder(properties, Clock.systemUTC());
    }

    public JwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
        return createJwtDecoder(properties, () -> null, () -> null, token -> true, null, clock);
    }

    public JwtDecoder createJwtDecoder(
            JwtProperties properties,
            Supplier<RegisteredClientRepository> registeredClientRepository,
            Supplier<ServiceAuthProperties> serviceAuthProperties,
            Predicate<Jwt> userSessionValidator,
            JwtKeyMaterial keyMaterial,
            Clock clock) {
        NimbusJwtDecoder decoder;
        if (keyMaterial != null) {
            DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
            processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
                    JWSAlgorithm.RS256,
                    keyMaterial.jwkSource()));
            decoder = new NimbusJwtDecoder(processor);
        } else {
            decoder = NimbusJwtDecoder.withSecretKey(properties.jwtSigningSecretKey())
                    .macAlgorithm(MacAlgorithm.HS256)
                    .build();
        }
        OAuth2TokenValidator<Jwt> issuerValidator =
                JwtValidators.createDefaultWithIssuer(properties.issuer());
        decoder.setJwtValidator(token -> {
            var issuerResult = issuerValidator.validate(token);
            if (issuerResult.hasErrors()) {
                return issuerResult;
            }
            if (!token.getAudience().contains(properties.audience())) {
                return invalidToken();
            }
            if ("service".equals(token.getClaimAsString("principal_type"))) {
                ServiceAuthProperties config = serviceAuthProperties.get();
                RegisteredClientRepository repository = registeredClientRepository.get();
                String clientId = token.getClaimAsString("client_id");
                List<String> scopes = token.getClaimAsStringList("scope");
                if (config == null
                        || !config.enabled()
                        || repository == null
                        || clientId == null
                        || !clientId.equals(token.getSubject())
                        || token.hasClaim("roles")
                        || scopes == null
                        || scopes.isEmpty()
                        || !config.allowedScopes().containsAll(scopes)) {
                    return invalidToken();
                }
                RegisteredClient client = repository.findByClientId(clientId);
                if (client == null) {
                    return invalidToken();
                }
                if (client.getClientSecretExpiresAt() != null
                        && !client.getClientSecretExpiresAt().isAfter(clock.instant())) {
                    return invalidToken();
                }
                if (!client.getScopes().containsAll(scopes)
                        || !ServiceClientTokenRevision.matches(
                                client, token.getClaim(ServiceClientTokenRevision.CLAIM))) {
                    return invalidToken();
                }
                return OAuth2TokenValidatorResult.success();
            }

            if (!token.hasClaim("principal_type")
                    && hasValidUserSubject(token)
                    && userSessionValidator.test(token)) {
                return OAuth2TokenValidatorResult.success();
            }
            return invalidToken();
        });
        return decoder;
    }

    private static boolean hasValidUserSubject(Jwt token) {
        try {
            UUID.fromString(token.getSubject());
            return true;
        } catch (IllegalArgumentException | NullPointerException exception) {
            return false;
        }
    }

    private static OAuth2TokenValidatorResult invalidToken() {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "The access token claims are not valid", null));
    }

}
