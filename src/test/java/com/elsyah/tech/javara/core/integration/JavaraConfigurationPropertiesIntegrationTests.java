package com.elsyah.tech.javara.core.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import com.elsyah.tech.javara.core.config.DatabaseProperties;
import com.elsyah.tech.javara.core.config.ExternalModuleConfigEnvironmentPostProcessor;
import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.config.RedisConnectionProperties;

class JavaraConfigurationPropertiesIntegrationTests {

	@Test
	void loadsPackagedModuleDefaultsAndBindsTypedValues() {
		contextRunner().run(context -> {
			assertTrue(context.getStartupFailure() == null, () -> causeMessages(context.getStartupFailure()));

			JavaraProperties properties = context.getBean(JavaraProperties.class);
			assertEquals("JAVARA", properties.name());
			assertEquals("UTC", properties.timeZone());
			assertEquals(JavaraProperties.TenancyMode.SINGLE, properties.tenancy().mode());
			assertEquals(JavaraProperties.JwtAlgorithm.RS256, properties.security().jwt().algorithm());
			assertEquals(JavaraProperties.JwtTransport.BEARER, properties.security().jwt().transport());
			assertEquals(JavaraProperties.MfaProfile.STANDARD, properties.security().mfa().profile());
			assertEquals(JavaraProperties.MfaMethod.EMAIL_OTP, properties.security().mfa().defaultMethod());
			assertEquals(List.of(JavaraProperties.MfaMethod.EMAIL_OTP, JavaraProperties.MfaMethod.WEBAUTHN),
					properties.security().mfa().allowedMethods());
			assertEquals(JavaraProperties.MfaRecoveryMode.DISABLED,
					properties.security().mfa().recoveryMode());
			assertEquals(JavaraProperties.PasswordHashAlgorithm.BCRYPT,
					properties.security().password().algorithm());
			assertNotNull(properties.security().bootstrapAdmin());
			assertFalse(properties.security().bootstrapAdmin().enabled());
			assertEquals(Duration.ofMinutes(5), properties.security().mfa().challengeTtl());
			assertEquals(Duration.ofSeconds(60), properties.security().authorizationCache().ttl());
			assertEquals(8080, context.getEnvironment().getProperty("server.port", Integer.class));
			assertEquals("jdbc:postgresql://127.0.0.1:5432/javara",
					context.getBean(DatabaseProperties.class).url());
			assertEquals(6379, context.getBean(RedisConnectionProperties.class).port());
			assertTrue(Binder.get(context.getEnvironment())
					.bind("spring.config.import", Bindable.listOf(String.class)).orElse(List.of())
					.contains("classpath:modules/smtp.yml"));
		});
	}

	@Test
	void springBootImportsPackagedAndExternalModules(@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Files.writeString(modulesDirectory.resolve("server.yml"), "server:\n  port: 8181\n");

		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(
				ConfigurationPropertiesConfiguration.class)
				.web(WebApplicationType.NONE)
				.run(
						"--spring.config.location=file:src/main/resources/application.yml",
						"--javara.config.modules-directory=" + modulesDirectory,
						"--app.email.smtp.host=smtp.example.test",
						"--app.email.smtp.username=javara",
						"--app.email.smtp.password=test-secret",
						"--app.email.smtp.sender=no-reply@example.test",
						"--spring.datasource.password=test-database-password")) {
			JavaraProperties properties = context.getBean(JavaraProperties.class);
			assertEquals("JAVARA", properties.name());
			assertEquals(8181, context.getEnvironment().getProperty("server.port", Integer.class));
			assertEquals(6379, context.getBean(RedisConnectionProperties.class).port());
		}
	}

	@Test
	void rejectsMissingSmtpSettings() {
		contextRunner(
				"app.email.smtp.host=",
				"app.email.smtp.username=",
				"app.email.smtp.password=",
				"app.email.smtp.sender=")
				.run(context -> {
					assertTrue(hasCauseMessage(context.getStartupFailure(),
							"SMTP host, valid port, username, password, and sender are required"));
				});
	}

	@Test
	void rejectsInvalidSmtpSettings() {
		contextRunner("app.email.smtp.sender=invalid-address").run(context -> {
			assertTrue(hasCauseMessage(context.getStartupFailure(),
					"SMTP host, valid port, username, password, and sender are required"));
		});
	}

	@Test
	void rejectsUnknownJwtEnumValues() {
		contextRunner("app.security.jwt.transport=BEERER").run(context -> {
			assertTrue(context.getStartupFailure() != null);
			assertTrue(causeMessages(context.getStartupFailure()).contains("BEERER"));
		});
	}

	@Test
	void acceptsArgon2PasswordHashConfiguration() {
		contextRunner("app.security.password.algorithm=ARGON2").run(context -> {
			assertTrue(context.getStartupFailure() == null,
					() -> causeMessages(context.getStartupFailure()));
			assertEquals(JavaraProperties.PasswordHashAlgorithm.ARGON2,
					context.getBean(JavaraProperties.class).security().password().algorithm());
		});
	}

	@Test
	void rejectsMd5AsANewPasswordHashAlgorithm() {
		contextRunner("app.security.password.algorithm=MD5").run(context -> {
			assertTrue(context.getStartupFailure() != null);
			assertTrue(causeMessages(context.getStartupFailure()).contains("MD5"));
		});
	}

	@Test
	void acceptsPhishingResistantMfaProfile() {
		contextRunner("app.security.mfa.profile=PHISHING_RESISTANT").run(context -> {
			assertTrue(context.getStartupFailure() == null,
					() -> causeMessages(context.getStartupFailure()));
			assertEquals(JavaraProperties.MfaProfile.PHISHING_RESISTANT,
					context.getBean(JavaraProperties.class).security().mfa().profile());
		});
	}

	@Test
	void acceptsCompleteSmtpSettings() {
		contextRunner().run(context -> {
			assertTrue(context.getStartupFailure() == null,
					() -> causeMessages(context.getStartupFailure()));
			assertEquals("smtp.example.test",
					context.getBean(JavaraProperties.class).email().smtp().host());
		});
	}

	@Test
	void rejectsMissingDatabaseCredentialsWithClearValidationMessage() {
		contextRunner("spring.datasource.password=").run(context -> {
			assertTrue(hasCauseMessage(context.getStartupFailure(), "PostgreSQL URL, username, and password"));
		});
	}

	@Test
	void reportsNotNullErrorsForMissingNestedValuesWithoutNullPointerException() {
		contextRunner(
				"app.server.timeouts.connection=",
				"app.server.limits.max-request-header-size=",
				"app.security.authorization-cache.ttl=")
				.run(context -> {
					String messages = causeMessages(context.getStartupFailure());
					assertTrue(messages.contains("must not be null"), messages);
					assertTrue(messages.contains("server.timeouts.connection"), messages);
					assertTrue(messages.contains("server.limits.maxRequestHeaderSize"), messages);
					assertTrue(messages.contains("security.authorizationCache.ttl"), messages);
				});
	}

	private boolean hasCauseMessage(Throwable failure, String message) {
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			if (cause.getMessage() != null && cause.getMessage().contains(message)) {
				return true;
			}
		}
		return false;
	}

	private String causeMessages(Throwable failure) {
		StringBuilder messages = new StringBuilder();
		for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
			messages.append(cause.getClass().getName()).append(": ")
					.append(cause.getMessage()).append('\n');
		}
		return messages.toString();
	}

	private ApplicationContextRunner contextRunner(String... overrides) {
		Map<String, Object> properties = new HashMap<>();
		properties.put("spring.config.location", "classpath:/application.yml");
		properties.put("spring.datasource.password", "test-database-password");
		properties.put("app.security.bootstrap-admin.enabled", "false");
		properties.put("app.email.smtp.host", "smtp.example.test");
		properties.put("app.email.smtp.username", "javara");
		properties.put("app.email.smtp.password", "test-secret");
		properties.put("app.email.smtp.sender", "no-reply@example.test");
		for (String override : overrides) {
			int separator = override.indexOf('=');
			properties.put(override.substring(0, separator), override.substring(separator + 1));
		}
		return new ApplicationContextRunner()
				.withInitializer(context -> {
					var propertySources = context.getEnvironment().getPropertySources();
					propertySources.addFirst(new MapPropertySource("configuration-test", properties));
					YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
					List<String> resources = new ArrayList<>(List.of("src/main/resources/application.yml"));
					for (String module : List.of(
							"server", "database", "redis", "security", "jwt", "mfa", "smtp", "tenancy", "idp")) {
						resources.add("modules/" + module + ".yml");
					}
					for (String resource : resources) {
						try {
							var configResource = resource.startsWith("src/main/")
									? new FileSystemResource(resource)
									: new ClassPathResource(resource);
							loader.load(resource, configResource)
									.forEach(propertySources::addLast);
						} catch (IOException exception) {
							throw new IllegalStateException(
									"Could not load packaged test configuration: " + resource, exception);
						}
					}
				})
				.withUserConfiguration(ConfigurationPropertiesConfiguration.class);
	}

	@Test
	void externalModuleValuesOverrideEnvironmentVariables(@TempDir Path tempDirectory) throws IOException {
		Path modulesDirectory = Files.createDirectory(tempDirectory.resolve("modules"));
		Files.writeString(modulesDirectory.resolve("smtp.yml"), "app:\n  name: External JAVARA\n");
		Files.writeString(modulesDirectory.resolve("server.yml"), "app:\n  name: Server Module JAVARA\n");

		StandardEnvironment environment = new StandardEnvironment();
		environment.getPropertySources().addFirst(new MapPropertySource("test-module-directory",
				Map.of("javara.config.modules-directory", modulesDirectory.toString())));
		environment.getPropertySources().replace("systemEnvironment",
				new MapPropertySource("systemEnvironment", Map.of("app.name", "Environment JAVARA")));

		new ExternalModuleConfigEnvironmentPostProcessor()
				.postProcessEnvironment(environment, new SpringApplication());

		assertEquals("External JAVARA", environment.getProperty("app.name"));
	}

	@Test
	void registersEnvironmentPostProcessorUsingSpringFactoriesMetadata() throws IOException {
		Properties factories = new Properties();
		try (InputStream input = getClass().getClassLoader().getResourceAsStream("META-INF/spring.factories")) {
			assertNotNull(input, "Spring factories metadata should be present");
			factories.load(input);
		}

		assertTrue(factories.getProperty("org.springframework.boot.EnvironmentPostProcessor")
				.contains(ExternalModuleConfigEnvironmentPostProcessor.class.getName()));
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties({
			JavaraProperties.class,
			DatabaseProperties.class,
			RedisConnectionProperties.class
	})
	static class ConfigurationPropertiesConfiguration {
	}
}
