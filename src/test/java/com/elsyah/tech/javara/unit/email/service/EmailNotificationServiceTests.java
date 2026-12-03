package com.elsyah.tech.javara.unit.email.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import com.elsyah.tech.javara.middleware.config.ApplicationBrandingProperties;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;
import com.elsyah.tech.javara.middleware.email.EmailSettings;
import com.elsyah.tech.javara.service.email.EmailEventType;
import com.elsyah.tech.javara.service.email.EmailMessageEvent;
import com.elsyah.tech.javara.service.email.EmailNotificationService;

class EmailNotificationServiceTests {
    @Test
    void publishesVerificationWithSingleUseTokenLink() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.registrationVerification("person@example.com", "opaque-token");

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        EmailMessageEvent event = eventCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(
                EmailEventType.REGISTRATION_VERIFICATION, event.type());
        org.junit.jupiter.api.Assertions.assertEquals("person@example.com", event.recipient());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Verify your Test Suite App email address", event.subject());
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "https://javara.example.com/api/v1/auth/email/verify?token=opaque-token"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains("Powered by JAVARA"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains("Test Suite App account"));
    }

    @Test
    void publishesSpecificButSafeNoticeForAnExistingRegistrationAddress() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.registrationAlreadyExists("person@example.com");

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        EmailMessageEvent event = eventCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(
                EmailEventType.REGISTRATION_ALREADY_EXISTS, event.type());
        org.junit.jupiter.api.Assertions.assertEquals("person@example.com", event.recipient());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Registration request for Test Suite App", event.subject());
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "an account is already registered here"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "No new account was created"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "sign in or use the password recovery option"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "you can ignore this message"));
        org.junit.jupiter.api.Assertions.assertFalse(event.body().contains("password123"));
        org.junit.jupiter.api.Assertions.assertFalse(event.body().contains("token="));
    }

    @Test
    void publishesVerificationStateNoticeWithoutInvalidatingAnOutstandingLink() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.registrationPendingVerification("person@example.com");

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        EmailMessageEvent event = eventCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(
                EmailEventType.REGISTRATION_PENDING_VERIFICATION, event.type());
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "already waiting for email verification"));
        org.junit.jupiter.api.Assertions.assertTrue(event.body().contains(
                "Use the most recent registration verification email"));
        org.junit.jupiter.api.Assertions.assertFalse(event.body().contains("token="));
    }

    @Test
    void publishesSecurityNoticeForEachNewSession() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.newSession("person@example.com");

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                EmailEventType.NEW_SESSION, eventCaptor.getValue().type());
        org.junit.jupiter.api.Assertions.assertEquals(
                "New Test Suite App sign-in", eventCaptor.getValue().subject());
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains("Test Suite App session"));
    }

    @Test
    void signInOtpEmailClearlyIdentifiesItsPurposeAndWarnsUsersNeverToShareTheCode() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.mfaSignInCode("person@example.com", "12345678", Duration.ofMinutes(5));

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Your Test Suite App sign-in verification code",
                eventCaptor.getValue().subject());
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains("complete sign-in"));
        org.junit.jupiter.api.Assertions.assertFalse(
                eventCaptor.getValue().body().contains("MFA setup"));
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains(
                        "No one from Test Suite App will ever ask you to share this code."));
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains(
                        "Do not share it with anyone, including anyone claiming to be support."));
    }

    @Test
    void enrollmentOtpEmailClearlyIdentifiesSetupAndCannotBeMistakenForSignIn() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.mfaEnrollmentCode("person@example.com", "12345678", Duration.ofMinutes(5));

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Your Test Suite App MFA enrollment code",
                eventCaptor.getValue().subject());
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains("enroll email OTP MFA"));
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains(
                        "This code is only for MFA setup and cannot be used to sign in."));
        org.junit.jupiter.api.Assertions.assertFalse(
                eventCaptor.getValue().body().contains("complete sign-in"));
        org.junit.jupiter.api.Assertions.assertTrue(
                eventCaptor.getValue().body().contains(
                        "No one from Test Suite App will ever ask you to share this code."));
    }

    @Test
    void suspiciousAuthenticationEmailUsesApplicationBrandAndTrustedResponseAdvice() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        EmailNotificationService service = service(true, publisher);

        service.suspiciousAuthentication(
                "person@example.com",
                "Repeated unsuccessful sign-in attempts were detected.");

        ArgumentCaptor<EmailMessageEvent> eventCaptor =
                ArgumentCaptor.forClass(EmailMessageEvent.class);
        verify(publisher).publishEvent(eventCaptor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                EmailEventType.SUSPICIOUS_AUTHENTICATION,
                eventCaptor.getValue().type());
        org.junit.jupiter.api.Assertions.assertEquals(
                "Test Suite App security alert: sign-in activity",
                eventCaptor.getValue().subject());
        org.junit.jupiter.api.Assertions.assertTrue(eventCaptor.getValue().body().contains(
                "Repeated unsuccessful sign-in attempts were detected."));
        org.junit.jupiter.api.Assertions.assertTrue(eventCaptor.getValue().body().contains(
                "using a trusted channel"));
    }

    @Test
    void disabledEmailDoesNotPublishMessage() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);

        service(false, publisher).passwordChanged("person@example.com");

        verify(publisher, never()).publishEvent(any());
    }

    private static EmailNotificationService service(
            boolean enabled,
            ApplicationEventPublisher publisher) {
        return new EmailNotificationService(
                new EmailSettings(
                        enabled,
                        Duration.ofHours(24),
                        "notify@example.com",
                        "https://javara.example.com"),
                publisher,
                new ApplicationIdentityProperties("Test Suite App"),
                new ApplicationBrandingProperties("JAVARA"));
    }
}
