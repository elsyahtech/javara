package com.elsyah.tech.javara.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 
 * TimeConfiguration
 * 
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Configuration
@EnableConfigurationProperties(TimeProperties.class)
public class TimeConfiguration {
    @Bean
    public Clock clock(TimeProperties properties) {
        return Clock.system(properties.zoneId());
    }
}
