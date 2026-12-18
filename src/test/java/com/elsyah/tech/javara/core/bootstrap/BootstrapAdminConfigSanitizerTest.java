package com.elsyah.tech.javara.core.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.FileSystemResource;

import com.elsyah.tech.javara.core.bootstrap.BootstrapAdminConfigSanitizer;

import org.springframework.core.env.PropertySource;

class BootstrapAdminConfigSanitizerTest {

	@Test
	void removesPersistedBootstrapPasswordAndDisablesFutureBootstrap(@TempDir Path tempDirectory)
			throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Path securityConfig = modulesDirectory.resolve("security.yml");
		Files.writeString(securityConfig, """
				app:
				  security:
				    password:
				      algorithm: BCRYPT
				    bootstrap-admin:
				      enabled: true
				      email: admin@example.test
				      password: 'a-secret-that-must-not-remain'
				""");

		new BootstrapAdminConfigSanitizer(modulesDirectory.toString()).removePersistedPassword();

		String sanitized = Files.readString(securityConfig);
		assertFalse(sanitized.contains("a-secret-that-must-not-remain"));
		PropertySource<?> properties = new YamlPropertySourceLoader()
				.load("security", new FileSystemResource(securityConfig))
				.getFirst();
		assertEquals("false", properties.getProperty("app.security.bootstrap-admin.enabled").toString());
		assertNull(properties.getProperty("app.security.bootstrap-admin.password"));
	}

	@Test
	void leavesSecurityConfigWithoutBootstrapPasswordUntouched(@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Path securityConfig = modulesDirectory.resolve("security.yml");
		String original = """
				app:
				  security:
				    password:
				      algorithm: BCRYPT
				    bootstrap-admin:
				      enabled: false
				""";
		Files.writeString(securityConfig, original);

		new BootstrapAdminConfigSanitizer(modulesDirectory.toString()).removePersistedPassword();

		assertEquals(original, Files.readString(securityConfig));
	}

	@Test
	void sanitizesCommentedCustomIndentationAndMultilinePasswordWithoutChangingSiblingSettings(
			@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Path securityConfig = modulesDirectory.resolve("security.yml");
		Files.writeString(securityConfig, """
				app: # application settings
				    security:  # security settings
				      bootstrap-admin: # first-run credentials
				        enabled: "true" # keep this comment
				        password: | # multiline secret
				          first-secret-line
				          second-secret-line
				        # keep this comment after the secret
				        email: admin@example.test
				      password-policy:
				        breached-password-hashes-file: ./config/password-hashes.txt
				spring:
				  datasource:
				    password: database-secret
				""");

		new BootstrapAdminConfigSanitizer(
				tempDirectory.resolve("modules/..").resolve("modules").toString())
				.removePersistedPassword();

		String sanitized = Files.readString(securityConfig);
		assertFalse(sanitized.contains("first-secret-line"));
		assertFalse(sanitized.contains("second-secret-line"));
		assertTrue(sanitized.contains("# keep this comment"));
		assertTrue(sanitized.contains("email: admin@example.test"));
		assertTrue(sanitized.contains("breached-password-hashes-file: ./config/password-hashes.txt"));
		assertTrue(sanitized.contains("password: database-secret"));
		assertTrue(sanitized.contains("enabled: false # keep this comment"));

		PropertySource<?> properties = new YamlPropertySourceLoader()
				.load("security", new FileSystemResource(securityConfig))
				.getFirst();
		assertEquals("false", properties.getProperty("app.security.bootstrap-admin.enabled").toString());
		assertNull(properties.getProperty("app.security.bootstrap-admin.password"));
	}

	@Test
	void ignoresPasswordsOutsideBootstrapAdmin(@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Path securityConfig = modulesDirectory.resolve("security.yml");
		String original = """
				spring:
				  datasource:
				    password: database-secret
				other:
				  bootstrap-admin: # unrelated configuration
				    password: unrelated-secret
				""";
		Files.writeString(securityConfig, original);

		new BootstrapAdminConfigSanitizer(modulesDirectory.toString()).removePersistedPassword();

		assertEquals(original, Files.readString(securityConfig));
	}

	@Test
	void refusesToRewriteFlowStyleBootstrapAdmin(@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Path securityConfig = modulesDirectory.resolve("security.yml");
		String original = """
				app:
				  security:
				    bootstrap-admin: { enabled: true, password: secret-value }
				""";
		Files.writeString(securityConfig, original);

		IllegalStateException exception = assertThrows(
				IllegalStateException.class,
				() -> new BootstrapAdminConfigSanitizer(modulesDirectory.toString()).removePersistedPassword());

		assertTrue(exception.getMessage().contains("Flow-style Bootstrap Admin YAML"));
		assertEquals(original, Files.readString(securityConfig));
	}
}
