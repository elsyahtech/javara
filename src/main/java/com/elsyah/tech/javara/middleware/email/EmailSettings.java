package com.elsyah.tech.javara.middleware.email;

import java.time.Duration;

/**
 * EmailSettings holds the email configuration for the application.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record EmailSettings(
        boolean enabled,
        Duration verificationTokenTtl,
        String fromAddress,
        String publicBaseUrl) {}
