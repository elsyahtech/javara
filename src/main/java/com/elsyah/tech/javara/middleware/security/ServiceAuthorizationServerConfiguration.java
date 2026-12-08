package com.elsyah.tech.javara.middleware.security;

import javax.sql.DataSource;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientCredentialsAuthenticationContext;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientCredentialsAuthenticationProvider;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientCredentialsAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientCredentialsAuthenticationValidator;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.config.annotation.web.configurers.oauth2.server.authorization.OAuth2AuthorizationServerConfigurer;

import com.elsyah.tech.javara.utils.security.PasswordHashService;

/**
 * ServiceAuthorizationServerConfiguration is a configuration class for setting up the service authorization server.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration
@ConditionalOnProperty(
        prefix = "app.security.service-auth",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
@EnableConfigurationProperties(ServiceAuthProperties.class)
public class ServiceAuthorizationServerConfiguration {
    @Bean
    public RegisteredClientRepository registeredClientRepository(DataSource dataSource) {
        return new JdbcRegisteredClientRepository(
                new JavaraPrefixedJdbcTemplate(dataSource));
    }

    @Bean
    public OAuth2AuthorizationService authorizationService(
            DataSource dataSource,
            RegisteredClientRepository registeredClientRepository) {
        return new org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService(
                new JavaraPrefixedJdbcTemplate(dataSource), registeredClientRepository);
    }

    @Bean
    public AuthorizationServerSettings authorizationServerSettings(
            JwtProperties properties) {
        return AuthorizationServerSettings.builder()
                .issuer(properties.issuer())
                .build();
    }

    @Bean
    public OAuth2TokenCustomizer<JwtEncodingContext> serviceAccessTokenCustomizer(
            JwtProperties properties) {
        return context -> {
            if (context.getTokenType().getValue().equals("access_token")) {
                if (properties.usesAsymmetricSigning()) {
                    context.getJwsHeader()
                            .algorithm(SignatureAlgorithm.RS256)
                            .keyId(properties.activeKeyId());
                } else {
                    context.getJwsHeader().algorithm(MacAlgorithm.HS256);
                }
                context.getClaims()
                        .audience(java.util.List.of(properties.audience()))
                        .claim("principal_type", "service")
                        .claim("client_id", context.getRegisteredClient().getClientId())
                        .claim(
                                ServiceClientTokenRevision.CLAIM,
                                ServiceClientTokenRevision.current(context.getRegisteredClient()));
                Map<String, Object> claimSources = context.getClaims().build().getClaims();
                properties.serviceClaimMappings().forEach((claim, source) -> {
                    Object value = claimSources.get(source);
                    if (value == null) {
                        throw new IllegalStateException(
                                "Configured JWT service claim source is unavailable: " + source);
                    }
                    context.getClaims().claim(claim, value);
                });
            }
        };
    }

    @Bean
    @Order(1)
    public SecurityFilterChain authorizationServerSecurityFilterChain(
            HttpSecurity http,
            ServiceAuthProperties serviceAuthProperties)
            throws Exception {
        OAuth2AuthorizationServerConfigurer authorizationServerConfigurer =
                new OAuth2AuthorizationServerConfigurer();
        RequestMatcher endpointsMatcher = authorizationServerConfigurer.getEndpointsMatcher();
        http.securityMatcher(endpointsMatcher)
                .with(authorizationServerConfigurer
                        .tokenEndpoint(tokenEndpoint -> tokenEndpoint.authenticationProviders(providers -> {
                            providers.forEach(provider -> {
                                if (provider instanceof OAuth2ClientCredentialsAuthenticationProvider
                                        clientCredentialsProvider) {
                                    clientCredentialsProvider.setAuthenticationValidator(
                                            context -> validateRequestedScopes(context, serviceAuthProperties));
                                }
                            });
                        })), Customizer.withDefaults())
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                .csrf(csrf -> csrf.ignoringRequestMatchers(endpointsMatcher))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    private static void validateRequestedScopes(
            OAuth2ClientCredentialsAuthenticationContext context,
            ServiceAuthProperties serviceAuthProperties) {
        OAuth2ClientCredentialsAuthenticationValidator.DEFAULT_SCOPE_VALIDATOR.accept(context);
        OAuth2ClientCredentialsAuthenticationToken authentication = context.getAuthentication();
        if (!serviceAuthProperties.allowedScopes().containsAll(authentication.getScopes())) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(
                            OAuth2ErrorCodes.INVALID_SCOPE,
                            "Requested scope is not allowed by the server configuration",
                            null));
        }
    }

    @Bean
    public PasswordEncoder serviceClientPasswordEncoder(PasswordHashService passwordHashService) {
        return passwordHashService.bcryptEncoder();
    }
}
