package com.elsyah.tech.javara.response.auth;

import java.util.List;

import com.elsyah.tech.javara.entity.auth.MfaMethod;

/**
 * Record for representing the status of multi-factor authentication for a user.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record MfaStatusResponse(
        boolean enabled,
        boolean requiredByPolicy,
        List<MfaMethod> allowedMethods,
        List<MfaMethod> enrolledMethods,
        MfaMethod preferredMethod) {}
