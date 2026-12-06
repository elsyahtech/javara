package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import com.elsyah.tech.javara.middleware.security.BootstrapAdminInitializer;
import com.elsyah.tech.javara.middleware.security.BootstrapAdminProperties;
import com.elsyah.tech.javara.service.user.BootstrapAdminService;

class BootstrapAdminInitializerTests {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(BootstrapAdminInitializerTestConfiguration.class);

    @Test
    void disabledBootstrapWithoutPasswordDoesNotProvisionAnAdministrator() {
        BootstrapAdminService bootstrapAdminService = mock(BootstrapAdminService.class);

        contextRunner
                .withBean(BootstrapAdminService.class, () -> bootstrapAdminService)
                .withPropertyValues(
                        "app.features.auth-api=true",
                        "app.security.bootstrap-admin.enabled=false",
                        "app.security.bootstrap-admin.email=bootstrap-admin@example.test")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(BootstrapAdminInitializer.class);
                    assertThat(context.getBean(BootstrapAdminProperties.class))
                            .extracting(
                                    BootstrapAdminProperties::enabled,
                                    BootstrapAdminProperties::password)
                            .containsExactly(false, null);
                    verifyNoInteractions(bootstrapAdminService);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(BootstrapAdminProperties.class)
    @Import(BootstrapAdminInitializer.class)
    static class BootstrapAdminInitializerTestConfiguration {}
}
