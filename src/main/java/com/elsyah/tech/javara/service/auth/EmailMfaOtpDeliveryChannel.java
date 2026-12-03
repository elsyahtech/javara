package com.elsyah.tech.javara.service.auth;

import java.time.Duration;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.entity.auth.MfaChallengePurpose;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.service.email.EmailNotificationService;

/**
 * MFA OTP delivery channel for sending one-time passwords via email.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Component
@ConditionalOnProperty(
        prefix = "app.features",
        name = "auth-api",
        havingValue = "true",
        matchIfMissing = true)
public class EmailMfaOtpDeliveryChannel implements MfaOtpDeliveryChannel {
    private final EmailNotificationService emailNotificationService;

    public EmailMfaOtpDeliveryChannel(EmailNotificationService emailNotificationService) {
        this.emailNotificationService = emailNotificationService;
    }

    @Override
    public MfaMethod method() {
        return MfaMethod.EMAIL_OTP;
    }

    @Override
    public boolean isEnabled() {
        return emailNotificationService.isEnabled();
    }

    @Override
    public void send(
            UserEntity user,
            String code,
            Duration ttl,
            MfaChallengePurpose purpose) {
        switch (purpose) {
            case LOGIN -> emailNotificationService.mfaSignInCode(user.getEmail(), code, ttl);
            case EMAIL_ENROLLMENT, REQUIRED_ENROLLMENT ->
                    emailNotificationService.mfaEnrollmentCode(user.getEmail(), code, ttl);
            case PASSKEY_ENROLLMENT ->
                    throw new IllegalArgumentException(
                            "Passkey enrollment does not use email OTP delivery");
        }
    }
}
