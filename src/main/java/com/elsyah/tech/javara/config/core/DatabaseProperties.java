package com.elsyah.tech.javara.config.core;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("spring.datasource")
public record DatabaseProperties(
		@NotBlank String url,
		@NotBlank String username,
		@NotBlank String password) {

	@AssertTrue(message = "PostgreSQL URL, username, and password must be configured")
	public boolean isPostgresqlConfigurationValid() {
		return url != null && url.startsWith("jdbc:postgresql://")
				&& username != null && !username.isBlank()
				&& password != null && !password.isBlank();
	}
}
