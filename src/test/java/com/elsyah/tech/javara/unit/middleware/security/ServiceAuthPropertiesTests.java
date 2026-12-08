package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.elsyah.tech.javara.middleware.security.ServiceAuthProperties;

class ServiceAuthPropertiesTests {
    @Test
    void defaultsToReadOnlyServiceScopes() {
        ServiceAuthProperties properties = new ServiceAuthProperties(null, null, null, null);

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(5));
        assertThat(properties.writeScopeEnabled()).isFalse();
        assertThat(properties.allowedScopes()).containsExactly("service.read");
    }

    @Test
    void enablingWriteScopeAddsItToTheEffectiveAllowlist() {
        ServiceAuthProperties properties = new ServiceAuthProperties(
                true,
                Duration.ofMinutes(5),
                Set.of("service.read"),
                true);

        assertThat(properties.allowedScopes())
                .containsExactlyInAnyOrder("service.read", "service.write");
    }

    @Test
    void disablingWriteScopeRemovesItEvenWhenTheBaseAllowlistContainsIt() {
        ServiceAuthProperties properties = new ServiceAuthProperties(
                true,
                Duration.ofMinutes(5),
                Set.of("service.read", "service.write"),
                false);

        assertThat(properties.allowedScopes()).containsExactly("service.read");
    }
}
