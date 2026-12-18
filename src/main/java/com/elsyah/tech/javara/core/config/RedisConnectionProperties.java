package com.elsyah.tech.javara.core.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("spring.data.redis")
public record RedisConnectionProperties(
		@NotBlank String host,
		@Min(1) @Max(65535) int port,
		String username,
		String password) {
}
