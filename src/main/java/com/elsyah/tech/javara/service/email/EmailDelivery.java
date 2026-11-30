package com.elsyah.tech.javara.service.email;

/**
 * Interface for delivering emails.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public interface EmailDelivery {
    void send(String recipient, String subject, String body);
}
