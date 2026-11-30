package com.elsyah.tech.javara.entity.auth;

/**
 * MfaMethod represents the method of a multi-factor authentication challenge.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public enum MfaMethod {
    EMAIL_OTP,
    SMS_OTP,
    WHATSAPP_OTP,
    WEBAUTHN
}
