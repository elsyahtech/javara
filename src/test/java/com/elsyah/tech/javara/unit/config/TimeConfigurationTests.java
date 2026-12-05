package com.elsyah.tech.javara.unit.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.elsyah.tech.javara.config.TimeConfiguration;

class TimeConfigurationTests {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TimeConfiguration.class);

    @Test
    void defaultsToUtc() {
        contextRunner.run(context -> {
            assertTrue(context.isRunning());
            assertEquals(ZoneId.of("UTC"), context.getBean(Clock.class).getZone());
        });
    }

    @Test
    void usesConfiguredZone() {
        contextRunner
                .withPropertyValues("app.time-zone=Asia/Jakarta")
                .run(context -> {
                    assertTrue(context.isRunning());
                    assertEquals(
                            ZoneId.of("Asia/Jakarta"),
                            context.getBean(Clock.class).getZone());
                });
    }

    @Test
    void rejectsUnknownZone() {
        contextRunner
                .withPropertyValues("app.time-zone=Invalid/Zone")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
}
