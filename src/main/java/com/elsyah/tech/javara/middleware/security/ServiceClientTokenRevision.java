package com.elsyah.tech.javara.middleware.security;

import java.math.BigDecimal;

import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;

public final class ServiceClientTokenRevision {
    public static final String SETTING = "javara.client.revision";
    public static final String CLAIM = "client_revision";

    private ServiceClientTokenRevision() {}

    public static long current(RegisteredClient client) {
        Object value = client.getClientSettings().getSetting(SETTING);
        if (value == null) {
            return 0;
        }
        Long revision = parseSetting(value);
        if (revision == null) {
            throw new IllegalStateException("Service client revision setting is invalid");
        }
        return revision;
    }

    public static long next(RegisteredClient client) {
        try {
            return Math.incrementExact(current(client));
        } catch (ArithmeticException exception) {
            throw new IllegalStateException("Service client revision is exhausted", exception);
        }
    }

    public static boolean matches(RegisteredClient client, Object claim) {
        long currentRevision = current(client);
        if (claim == null) {
            return currentRevision == 0;
        }
        Long tokenRevision = parseNonNegative(claim);
        return tokenRevision != null && tokenRevision == currentRevision;
    }

    private static Long parseSetting(Object value) {
        if (value instanceof String text) {
            try {
                long revision = Long.parseLong(text);
                return revision < 0 ? null : revision;
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        return parseNonNegative(value);
    }

    private static Long parseNonNegative(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        try {
            long revision = new BigDecimal(number.toString()).longValueExact();
            return revision < 0 ? null : revision;
        } catch (NumberFormatException | ArithmeticException exception) {
            return null;
        }
    }
}
