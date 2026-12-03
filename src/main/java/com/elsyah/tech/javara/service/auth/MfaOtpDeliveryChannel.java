package com.elsyah.tech.javara.service.auth;

import java.time.Duration;

import com.elsyah.tech.javara.entity.auth.MfaChallengePurpose;
import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.user.UserEntity;

/**
 * Interface for defining MFA OTP delivery channels.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public interface MfaOtpDeliveryChannel {
    MfaMethod method();

    boolean isEnabled();

    void send(UserEntity user, String code, Duration ttl, MfaChallengePurpose purpose);
}
