package com.elsyah.tech.javara.response.auth;

import java.time.Instant;
import java.util.UUID;

/**
 * Record for representing the response to a session request.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record SessionResponse(
        UUID sessionId,
        Instant startedAt,
        Instant lastActivityAt,
        Instant expiresAt,
        boolean current) {}
