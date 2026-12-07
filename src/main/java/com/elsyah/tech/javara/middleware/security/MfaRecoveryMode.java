package com.elsyah.tech.javara.middleware.security;

public enum MfaRecoveryMode {
    DISABLED,
    ADMIN_ASSISTED,
    EMAIL_LINK,
    BOTH;

    public boolean allowsAdminAssistedRecovery() {
        return this == ADMIN_ASSISTED || this == BOTH;
    }

    public boolean allowsEmailLinkRecovery() {
        return this == EMAIL_LINK || this == BOTH;
    }
}
