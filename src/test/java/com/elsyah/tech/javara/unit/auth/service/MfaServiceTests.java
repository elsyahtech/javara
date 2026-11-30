package com.elsyah.tech.javara.unit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;

import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.JwtProperties;
import com.elsyah.tech.javara.middleware.security.MfaProfile;
import com.elsyah.tech.javara.middleware.security.MfaProperties;
import com.elsyah.tech.javara.repository.auth.MfaChallengeRepository;
import com.elsyah.tech.javara.repository.auth.UserMfaMethodRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.service.auth.MfaRecoveryRequiredEvent;
import com.elsyah.tech.javara.service.auth.MfaService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.auth.SuspiciousAuthenticationService;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

import tools.jackson.databind.ObjectMapper;

class MfaServiceTests {
    @Test
    void phishingResistantRiskStepUpRequiresAnExistingAuthenticatorAndPublishesRecoveryEvent() {
        UUID userId = UUID.randomUUID();
        UserMfaMethodRepository methodRepository = mock(UserMfaMethodRepository.class);
        when(methodRepository.findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(userId))
                .thenReturn(List.of());
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        MfaService service = new MfaService(
                new MfaProperties(
                        true,
                        true,
                        MfaProfile.PHISHING_RESISTANT,
                        MfaMethod.WEBAUTHN,
                        Set.of(MfaMethod.WEBAUTHN),
                        Duration.ofMinutes(5),
                        5,
                        "auth.example.com",
                        Set.of("https://app.example.com")),
                mock(MfaChallengeRepository.class),
                methodRepository,
                mock(UserRepository.class),
                mock(SessionRevocationService.class),
                mock(PasswordHashService.class),
                mock(EmailNotificationService.class),
                List.of(),
                mock(PublicKeyCredentialUserEntityRepository.class),
                mock(UserCredentialRepository.class),
                mock(WebAuthnRelyingPartyOperations.class),
                mock(ObjectMapper.class),
                mock(JwtProperties.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneOffset.UTC),
                eventPublisher);
        UserEntity user = new UserEntity();
        user.setId(userId);

        var result = service.beginRiskStepUp(user);

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        assertNull(result.data());
        verify(eventPublisher).publishEvent(new MfaRecoveryRequiredEvent(userId));
    }
}
