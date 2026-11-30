package com.elsyah.tech.javara.service.email;

/**
 * Record representing an email message event.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public record EmailMessageEvent(
        EmailEventType type,
        String recipient,
        String subject,
        String body) {}
