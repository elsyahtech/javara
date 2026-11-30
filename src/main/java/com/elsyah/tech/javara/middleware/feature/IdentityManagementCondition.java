package com.elsyah.tech.javara.middleware.feature;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * IdentityManagementCondition is a condition for determining if identity management features should be enabled.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public final class IdentityManagementCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        boolean authApi = context.getEnvironment()
                .getProperty("app.features.auth-api", Boolean.class, true);
        boolean identityManagement = context.getEnvironment()
                .getProperty("app.features.identity-management", Boolean.class, false);
        return authApi || identityManagement;
    }
}
