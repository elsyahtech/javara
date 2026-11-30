package com.elsyah.tech.javara.middleware.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.jwk.source.JWKSource;

/**
 * JwtKeyMaterialConfiguration is a configuration class for setting up JWT key material.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.security.jwt",
        name = "private-key-location")
public class JwtKeyMaterialConfiguration {
    @Bean
    JwtKeyMaterial jwtKeyMaterial(
            JwtProperties properties,
            ResourceLoader resourceLoader) {
        return JwtKeyMaterial.load(properties, resourceLoader);
    }

    @Bean
    JWKSource<SecurityContext> javaraJwkSource(JwtKeyMaterial keyMaterial) {
        return keyMaterial.jwkSource();
    }
}
