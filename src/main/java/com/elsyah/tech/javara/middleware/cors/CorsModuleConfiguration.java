package com.elsyah.tech.javara.middleware.cors;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * CorsModuleConfiguration is a configuration class for setting up CORS (Cross-Origin Resource Sharing).
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CorsProperties.class)
public class CorsModuleConfiguration {
    private static final String EMAIL_VERIFICATION_PATH = "/api/v1/auth/email/verify";
    private static final String PASSWORD_RESET_PATH = "/api/v1/auth/password/reset";
    private static final String MFA_RECOVERY_PATH = "/api/v1/auth/mfa/recovery";

    @Bean
    @ConditionalOnProperty(prefix = "app.web.cors", name = "enabled", havingValue = "true")
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(properties.normalizedAllowedMethods());
        cors.setAllowedHeaders(properties.allowedHeaders());
        cors.setExposedHeaders(properties.exposedHeaders());
        cors.setAllowCredentials(properties.allowCredentials());
        cors.setMaxAge(properties.maxAgeSeconds());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        // Avoid globally allowing opaque origins; these are token-protected same-origin forms.
        return request -> isSameOriginTokenFormNavigation(request)
                ? null
                : source.getCorsConfiguration(request);
    }

    private boolean isSameOriginTokenFormNavigation(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        return "POST".equalsIgnoreCase(request.getMethod())
                && (EMAIL_VERIFICATION_PATH.equals(servletPath)
                        || PASSWORD_RESET_PATH.equals(servletPath)
                        || MFA_RECOVERY_PATH.equals(servletPath))
                && "null".equals(request.getHeader(HttpHeaders.ORIGIN))
                && "same-origin".equals(request.getHeader("Sec-Fetch-Site"))
                && "navigate".equals(request.getHeader("Sec-Fetch-Mode"))
                && "document".equals(request.getHeader("Sec-Fetch-Dest"))
                && "?1".equals(request.getHeader("Sec-Fetch-User"));
    }
}
