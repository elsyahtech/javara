package com.elsyah.tech.javara.service.email;

/**
 * Enum representing different types of email events.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public enum EmailEventType {
    REGISTRATION_VERIFICATION,
    REGISTRATION_ALREADY_EXISTS,
    REGISTRATION_PENDING_VERIFICATION,
    TENANT_INVITATION,
    EMAIL_CHANGE_VERIFICATION,
    PASSWORD_RESET_REQUESTED,
    PASSWORD_RESET_SUPPORT_AUTHORIZED,
    EMERGENCY_PASSWORD_RESET,
    MFA_RECOVERY_LINK,
    MFA_RECOVERY_ADMIN_RESET,
    MFA_RECOVERY_COMPLETED,
    PASSWORD_CHANGED,
    EMAIL_CHANGED,
    NEW_SESSION,
    MFA_ONE_TIME_CODE,
    SUSPICIOUS_AUTHENTICATION,
    SECURITY_SETTINGS_CHANGED
}
