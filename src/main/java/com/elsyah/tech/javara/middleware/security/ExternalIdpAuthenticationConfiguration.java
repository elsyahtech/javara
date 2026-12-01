package com.elsyah.tech.javara.middleware.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.elsyah.tech.javara.middleware.tenancy.TenantContextFilter;
import com.elsyah.tech.javara.middleware.tenancy.TenancyMode;
import com.elsyah.tech.javara.middleware.tenancy.TenancyProperties;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;

/**
 * ExternalIdpAuthenticationConfiguration is a configuration class for setting up external IDP authentication.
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
@EnableConfigurationProperties(ExternalIdpProperties.class)
public class ExternalIdpAuthenticationConfiguration {
    @Bean
    @Primary
    public ExternalIdpJwtAuthenticationConverter externalIdpJwtAuthenticationConverter(
            ExternalIdpProperties properties,
            TenancyProperties tenancyProperties,
            JwtProperties jwtProperties,
            ExternalIdentityService externalIdentityService,
            UserRoleService userRoleService) {
        validateAuthorizationModes(properties, tenancyProperties, jwtProperties);
        return new ExternalIdpJwtAuthenticationConverter(
                properties, externalIdentityService, userRoleService);
    }

    static void validateAuthorizationModes(
            ExternalIdpProperties properties,
            TenancyProperties tenancyProperties,
            JwtProperties jwtProperties) {
        if (jwtProperties.transport() != TokenTransport.BEARER) {
            throw new IllegalStateException(
                    "External IdP authentication requires app.security.jwt.transport=BEARER; "
                            + "COOKIE transport does not accept external user Bearer tokens.");
        }
        if (tenancyProperties.mode() == TenancyMode.SHARED
                && properties.providers().stream().anyMatch(provider ->
                        provider.authorizationMode()
                                == ExternalIdpProperties.AuthorizationMode.CLAIMS)) {
            throw new IllegalStateException(
                    "External IdP CLAIMS authorization is not supported in SHARED tenancy; "
                            + "use JAVARA_ROLES so authorities are resolved for the active tenant.");
        }
    }

    @Bean
    @Order(1)
    @ConditionalOnProperty(
            prefix = "app.features",
            name = "identity-management",
            havingValue = "true")
    public SecurityFilterChain externalInvitationAuthenticationChain(
            HttpSecurity http,
            JwtDecoder externalIdpJwtDecoder,
            TenantContextFilter tenantContextFilter) throws Exception {
        http.securityMatcher("/api/v1/external/invitations/accept")
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .decoder(externalIdpJwtDecoder)
                                .jwtAuthenticationConverter(new JwtAuthenticationConverter())));
        http.addFilterBefore(tenantContextFilter, BearerTokenAuthenticationFilter.class);
        return http.build();
    }
}
