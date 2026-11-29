package com.elsyah.tech.javara.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.elsyah.tech.javara.middleware.store.RedisRateLimitStore;
import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
        "app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.security.jwt.transport=BEARER",
        "app.security.bootstrap-admin.enabled=false",
        "app.middleware.rate-limit.login.max-requests=1",
        "app.middleware.rate-limit.login.key-prefix=test:javara:redis-unavailable"
})
@AutoConfigureMockMvc
@Import(RedisUnavailableAfterStartupIntegrationTests.FailureModeConfiguration.class)
class RedisUnavailableAfterStartupIntegrationTests extends PostgresRedisTestSupport {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SwitchableRedisRateLimitStore rateLimitStore;

    @Test
    void returnsServiceUnavailableWhenRedisFailsAfterSuccessfulStartup() throws Exception {
        rateLimitStore.setUnavailable(true);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.httpCode").value(503));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailureModeConfiguration {
        @Bean
        @Primary
        SwitchableRedisRateLimitStore switchableRedisRateLimitStore(
                StringRedisTemplate redisTemplate) {
            return new SwitchableRedisRateLimitStore(redisTemplate);
        }
    }

    static class SwitchableRedisRateLimitStore extends RedisRateLimitStore {
        private final AtomicBoolean unavailable = new AtomicBoolean();

        SwitchableRedisRateLimitStore(StringRedisTemplate redisTemplate) {
            super(redisTemplate);
        }

        void setUnavailable(boolean value) {
            unavailable.set(value);
        }

        @Override
        public long incrementAndGetRetryAfterMillis(
                String key,
                int maxRequests,
                Duration window) {
            if (unavailable.get()) {
                throw new RedisConnectionFailureException("Redis unavailable after startup");
            }
            return super.incrementAndGetRetryAfterMillis(key, maxRequests, window);
        }
    }
}
