package com.elsyah.tech.javara.unit.middleware.ratelimit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessResourceFailureException;

import com.elsyah.tech.javara.middleware.feature.FeatureModulesProperties;
import com.elsyah.tech.javara.middleware.ratelimit.RateLimitUnavailableException;
import com.elsyah.tech.javara.middleware.ratelimit.RegisterRateLimitProperties;
import com.elsyah.tech.javara.middleware.ratelimit.RegistrationEmailNotificationLimiter;
import com.elsyah.tech.javara.middleware.store.RedisRateLimitStore;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;

class RegistrationEmailNotificationLimiterTests {
    @Test
    void hashesNormalizedEmailAndUsesTheConfiguredCooldown() throws Exception {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        when(store.incrementAndGetRetryAfterMillis(
                        anyString(), eq(1), eq(Duration.ofMinutes(15))))
                .thenReturn(0L);
        RegistrationEmailNotificationLimiter limiter = limiter(store, true);

        assertTrue(limiter.tryAcquire(" Person@Example.com "));

        String expectedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest("person@example.com".getBytes(StandardCharsets.UTF_8)));
        verify(store).incrementAndGetRetryAfterMillis(
                eq("test:register:notice:email:" + expectedHash),
                eq(1),
                eq(Duration.ofMinutes(15)));
    }

    @Test
    void scopesAddressLimitKeysToTheActiveTenant() {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        when(store.incrementAndGetRetryAfterMillis(
                        anyString(), eq(1), eq(Duration.ofMinutes(15))))
                .thenReturn(0L);
        RegistrationEmailNotificationLimiter limiter = limiter(store, true);
        java.util.UUID tenantId = java.util.UUID.randomUUID();
        TenantContextHolder.set(new TenantContextHolder.TenantContext(tenantId, "acme"));

        try {
            assertTrue(limiter.tryAcquire("person@example.com"));
        } finally {
            TenantContextHolder.clear();
        }

        org.mockito.ArgumentCaptor<String> key = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(store).incrementAndGetRetryAfterMillis(
                key.capture(), eq(1), eq(Duration.ofMinutes(15)));
        org.junit.jupiter.api.Assertions.assertTrue(
                key.getValue().contains(":tenant:" + tenantId + ":"));
    }

    @Test
    void suppressesFurtherNotificationsWithinTheCooldown() {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        when(store.incrementAndGetRetryAfterMillis(
                        anyString(), eq(1), eq(Duration.ofMinutes(15))))
                .thenReturn(1L);
        RegistrationEmailNotificationLimiter limiter = limiter(store, true);

        assertFalse(limiter.tryAcquire("person@example.com"));
    }

    @Test
    void doesNotUseRedisWhenRegistrationNotificationLimitingIsDisabled() {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        RegistrationEmailNotificationLimiter limiter = limiter(store, false);

        assertTrue(limiter.tryAcquire("person@example.com"));

        verifyNoInteractions(store);
    }

    @Test
    void doesNotUseRedisWhenRateLimitingFeatureIsDisabled() {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        ObjectProvider<RedisRateLimitStore> storeProvider = mock(ObjectProvider.class);
        ObjectProvider<RegisterRateLimitProperties> propertiesProvider =
                mock(ObjectProvider.class);
        when(storeProvider.getIfAvailable()).thenReturn(store);
        when(propertiesProvider.getIfAvailable()).thenReturn(new RegisterRateLimitProperties(
                5,
                Duration.ofHours(1),
                "test:register",
                true,
                1,
                Duration.ofMinutes(15),
                "test:register:notice",
                true));
        RegistrationEmailNotificationLimiter limiter =
                new RegistrationEmailNotificationLimiter(
                        storeProvider,
                        propertiesProvider,
                        new FeatureModulesProperties(null, null, false, null));

        assertTrue(limiter.tryAcquire("person@example.com"));

        verifyNoInteractions(store, propertiesProvider);
    }

    @Test
    void reportsRedisFailuresToCallers() {
        RedisRateLimitStore store = mock(RedisRateLimitStore.class);
        when(store.incrementAndGetRetryAfterMillis(
                        anyString(), eq(1), eq(Duration.ofMinutes(15))))
                .thenThrow(new DataAccessResourceFailureException("Redis unavailable"));
        RegistrationEmailNotificationLimiter limiter = limiter(store, true);

        assertThrows(
                RateLimitUnavailableException.class,
                () -> limiter.tryAcquire("person@example.com"));
    }

    @SuppressWarnings("unchecked")
    private static RegistrationEmailNotificationLimiter limiter(
            RedisRateLimitStore store, boolean enabled) {
        ObjectProvider<RedisRateLimitStore> storeProvider = mock(ObjectProvider.class);
        ObjectProvider<RegisterRateLimitProperties> propertiesProvider =
                mock(ObjectProvider.class);
        when(storeProvider.getIfAvailable()).thenReturn(store);
        when(propertiesProvider.getIfAvailable()).thenReturn(new RegisterRateLimitProperties(
                5,
                Duration.ofHours(1),
                "test:register",
                true,
                1,
                Duration.ofMinutes(15),
                "test:register:notice",
                enabled));
        return new RegistrationEmailNotificationLimiter(
                storeProvider,
                propertiesProvider,
                new FeatureModulesProperties(null, null, true, null));
    }
}
