package com.elsyah.tech.javara.service.auth;

import java.util.UUID;

/**
 * Event for indicating that MFA recovery is required.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaRecoveryRequiredEvent(UUID userId) {}
