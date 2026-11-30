package com.elsyah.tech.javara.response.auth;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.elsyah.tech.javara.entity.auth.MfaMethod;

/**
 * Record for representing the response to a multi-factor authentication challenge.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaChallengeResponse(
        UUID challengeId,
        MfaMethod method,
        List<MfaMethod> availableMethods,
        String action,
        Object options,
        Instant expiresAt) {}
