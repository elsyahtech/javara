package com.elsyah.tech.javara.utils.security;

import java.util.Locale;

/**
 * Enum representing the supported password hashing algorithms.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2024-06-15
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public enum PasswordAlgorithm {
    ARGON2,
    BCRYPT;

    public static PasswordAlgorithm fromConfiguration(String algorithm) {
        if (algorithm == null || algorithm.isBlank()) {
            throw new IllegalArgumentException(
                    "app.security.password.algorithm must not be blank");
        }

        try {
            return valueOf(algorithm.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported password algorithm '" + algorithm
                            + "'. Supported values are: ARGON2, BCRYPT",
                    exception);
        }
    }
}