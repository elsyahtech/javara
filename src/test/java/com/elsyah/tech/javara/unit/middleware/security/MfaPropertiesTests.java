package com.elsyah.tech.javara.unit.middleware.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.middleware.security.MfaProfile;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.middleware.security.MfaRecoveryMode;

class MfaPropertiesTests {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(MfaPropertiesTestConfiguration.class);

    @Test
    void acceptsPhishingResistantProfileWithRequiredWebAuthnOnly() {
        assertDoesNotThrow(() -> new MfaProperties(
                true,
                true,
                MfaProfile.PHISHING_RESISTANT,
                MfaMethod.WEBAUTHN,
                Set.of(MfaMethod.WEBAUTHN),
                Duration.ofMinutes(5),
                5,
                "auth.example.com",
                Set.of("https://app.example.com")));
    }

    @Test
    void rejectsEmailAsAnAllowedMethodInPhishingResistantProfile() {
        assertThrows(IllegalArgumentException.class, () -> new MfaProperties(
                true,
                true,
                MfaProfile.PHISHING_RESISTANT,
                MfaMethod.WEBAUTHN,
                Set.of(MfaMethod.EMAIL_OTP, MfaMethod.WEBAUTHN),
                Duration.ofMinutes(5),
                5,
                "auth.example.com",
                Set.of("https://app.example.com")));
    }

    @Test
    void rejectsOptionalMfaInPhishingResistantProfile() {
        assertThrows(IllegalArgumentException.class, () -> new MfaProperties(
                true,
                false,
                MfaProfile.PHISHING_RESISTANT,
                MfaMethod.WEBAUTHN,
                Set.of(MfaMethod.WEBAUTHN),
                Duration.ofMinutes(5),
                5,
                "auth.example.com",
                Set.of("https://app.example.com")));
    }

    @Test
    void acceptsBothMfaRecoveryModesWhenMfaIsEnabled() {
        assertDoesNotThrow(() -> new MfaProperties(
                true,
                false,
                MfaProfile.STANDARD,
                MfaMethod.EMAIL_OTP,
                Set.of(MfaMethod.EMAIL_OTP, MfaMethod.WEBAUTHN),
                Duration.ofMinutes(5),
                5,
                "localhost",
                Set.of("http://localhost:3000"),
                MfaRecoveryMode.BOTH));
    }

    @Test
    void rejectsEnabledRecoveryWhenMfaIsDisabled() {
        assertThrows(IllegalArgumentException.class, () -> new MfaProperties(
                false,
                false,
                MfaProfile.STANDARD,
                MfaMethod.EMAIL_OTP,
                Set.of(),
                Duration.ofMinutes(5),
                5,
                "localhost",
                Set.of("http://localhost:3000"),
                MfaRecoveryMode.BOTH));
    }

    @Test
    void bindsConfiguredRecoveryMode() {
        contextRunner
                .withPropertyValues(
                        "app.security.mfa.enabled=true",
                        "app.security.mfa.recovery-mode=EMAIL_LINK")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(MfaProperties.class).recoveryMode())
                            .isEqualTo(MfaRecoveryMode.EMAIL_LINK);
                });
    }

    @Test
    void applicationStartupRejectsConflictingPhishingResistantConfiguration() {
        contextRunner
                .withPropertyValues(
                        "app.security.mfa.enabled=true",
                        "app.security.mfa.required=true",
                        "app.security.mfa.profile=PHISHING_RESISTANT",
                        "app.security.mfa.default-method=WEBAUTHN",
                        "app.security.mfa.allowed-methods[0]=EMAIL_OTP",
                        "app.security.mfa.allowed-methods[1]=WEBAUTHN")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalArgumentException.class)
                            .hasStackTraceContaining("allowed-methods containing only WEBAUTHN");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(MfaProperties.class)
    static class MfaPropertiesTestConfiguration {}
}
