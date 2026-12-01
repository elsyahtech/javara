package com.elsyah.tech.javara.middleware.security;

import java.util.Set;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * JwtDeploymentConfiguration is a configuration class for setting up JWT deployment validation.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.features",
        name = "resource-server",
        havingValue = "true",
        matchIfMissing = true)
public class JwtDeploymentConfiguration {
    private static final Set<String> PRODUCTION_PROFILES =
            Set.of("prod", "production", "staging");

    @Bean
    ApplicationRunner validateJwtDeployment(
            JwtProperties properties,
            Environment environment) {
        return arguments -> {
            boolean production = java.util.Arrays.stream(environment.getActiveProfiles())
                    .map(String::toLowerCase)
                    .anyMatch(PRODUCTION_PROFILES::contains);
            boolean authApiEnabled = environment.getProperty(
                    "app.features.auth-api", Boolean.class, true);
            if (authApiEnabled && !properties.hasInternalHmacKey()) {
                throw new IllegalStateException(
                        "Built-in authentication requires app.security.jwt.internal-hmac-key "
                                + "for MFA verification and authentication-source fingerprinting; "
                                + "run 'make jwt-setup' or 'make setup'.");
            }
            if (production && !properties.usesAsymmetricSigning()) {
                throw new IllegalStateException(
                        "Production JWT issuance requires configured asymmetric signing keys; "
                                + "run 'make jwt-setup' and configure the production key paths.");
            }
            if (production && !properties.issuer().startsWith("https://")) {
                throw new IllegalStateException(
                        "Production JWT issuer must use HTTPS.");
            }
        };
    }
}
