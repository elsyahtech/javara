package com.elsyah.tech.javara.response.auth;

import java.time.Instant;
import java.util.Set;

public record ServiceClientSummaryResponse(
        String clientId,
        String name,
        Set<String> scopes,
        Instant createdAt,
        String status) {
}
