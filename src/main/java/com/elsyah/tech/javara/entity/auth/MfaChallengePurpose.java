package com.elsyah.tech.javara.entity.auth;

/**
 * MfaChallengePurpose represents the purpose of a multi-factor authentication challenge.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public enum MfaChallengePurpose {
    LOGIN,
    EMAIL_ENROLLMENT,
    PASSKEY_ENROLLMENT,
    REQUIRED_ENROLLMENT
}
