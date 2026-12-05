package com.elsyah.tech.javara.unit.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.elsyah.tech.javara.middleware.config.ApplicationBrandingProperties;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityConfiguration;
import com.elsyah.tech.javara.middleware.config.ApplicationIdentityProperties;

class ApplicationIdentityConfigurationTests {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ApplicationIdentityConfiguration.class);

    @Test
    void defaultsApplicationNameAndAttributionToJavara() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(ApplicationIdentityProperties.class).name())
                    .isEqualTo("JAVARA");
            assertThat(context.getBean(ApplicationBrandingProperties.class).poweredBy())
                    .isEqualTo("JAVARA");
        });
    }

    @Test
    void bindsConfiguredNameAndAllowsAttributionToBeDisabled() {
        contextRunner
                .withPropertyValues(
                        "app.name=Customer Portal",
                        "app.branding.powered-by=")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(ApplicationIdentityProperties.class).name())
                            .isEqualTo("Customer Portal");
                    assertThat(context.getBean(ApplicationBrandingProperties.class).poweredBy())
                            .isEmpty();
                });
    }
}
