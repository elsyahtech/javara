package com.elsyah.tech.javara.core.projection.identity;

import java.time.Instant;
import java.util.UUID;

public interface UserAccountProjection {
    UUID getAccountId();
    String getEmail();
    String getActive();
    Instant getCreatedAt();
    Instant getUpdatedAt();
    Instant getDeletedAt();
}
