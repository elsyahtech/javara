package com.elsyah.tech.javara.middleware.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.middleware.feature.FeatureModulesProperties;
import com.elsyah.tech.javara.middleware.store.RedisRateLimitStore;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;

@Component
public class RegistrationEmailNotificationLimiter {
    private final ObjectProvider<RedisRateLimitStore> storeProvider;
    private final ObjectProvider<RegisterRateLimitProperties> propertiesProvider;
    private final FeatureModulesProperties featureModules;

    @Autowired
    public RegistrationEmailNotificationLimiter(
            ObjectProvider<RedisRateLimitStore> storeProvider,
            ObjectProvider<RegisterRateLimitProperties> propertiesProvider,
            FeatureModulesProperties featureModules) {
        this.storeProvider = storeProvider;
        this.propertiesProvider = propertiesProvider;
        this.featureModules = featureModules;
    }

    private RegistrationEmailNotificationLimiter() {
        storeProvider = null;
        propertiesProvider = null;
        featureModules = new FeatureModulesProperties(null, null, false, null);
    }

    public static RegistrationEmailNotificationLimiter unlimited() {
        return new RegistrationEmailNotificationLimiter();
    }

    public boolean tryAcquire(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Registration email must not be blank");
        }
        if (!Boolean.TRUE.equals(featureModules.rateLimiting())) {
            return true;
        }

        RegisterRateLimitProperties properties = propertiesProvider == null
                ? null
                : propertiesProvider.getIfAvailable();
        if (properties == null || !properties.notificationEnabled()) {
            return true;
        }

        RedisRateLimitStore store = storeProvider.getIfAvailable();
        if (store == null) {
            throw new IllegalStateException(
                    "Registration email notification rate limiting requires Redis");
        }

        String tenantScope = TenantContextHolder.current()
                .map(context -> ":tenant:" + context.tenantId())
                .orElse("");
        String key = properties.notificationKeyPrefix()
                + tenantScope
                + ":email:"
                + hash(email.trim().toLowerCase(Locale.ROOT));
        long retryAfterMillis;
        try {
            retryAfterMillis = store.incrementAndGetRetryAfterMillis(
                    key,
                    properties.notificationMaxRequests(),
                    properties.notificationWindow());
        } catch (DataAccessException | IllegalStateException exception) {
            throw new RateLimitUnavailableException(exception);
        }
        return retryAfterMillis == 0;
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
