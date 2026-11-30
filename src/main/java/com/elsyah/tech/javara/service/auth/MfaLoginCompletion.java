package com.elsyah.tech.javara.service.auth;

import java.util.UUID;

import com.elsyah.tech.javara.entity.auth.MfaMethod;

/**
 * Record for representing the completion of MFA login.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaLoginCompletion(UUID userId, MfaMethod method) {}
