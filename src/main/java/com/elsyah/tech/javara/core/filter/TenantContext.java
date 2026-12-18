package com.elsyah.tech.javara.core.filter;

import java.util.UUID;

public record TenantContext(UUID tenantId, String timeZone) {
}
