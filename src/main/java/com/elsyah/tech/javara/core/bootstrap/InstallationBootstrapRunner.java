package com.elsyah.tech.javara.core.bootstrap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.elsyah.tech.javara.core.config.JavaraProperties;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService.BootstrapCommand;
import com.elsyah.tech.javara.core.service.bootstrap.InstallationBootstrapService.InitializationResult;

@Component
public class InstallationBootstrapRunner implements ApplicationRunner {

	private static final Logger LOGGER = LoggerFactory.getLogger(InstallationBootstrapRunner.class);

	private final JavaraProperties properties;
	private final InstallationBootstrapService bootstrapService;
	private final BootstrapAdminConfigSanitizer configSanitizer;

	public InstallationBootstrapRunner(
			JavaraProperties properties,
			InstallationBootstrapService bootstrapService,
			BootstrapAdminConfigSanitizer configSanitizer) {
		this.properties = properties;
		this.bootstrapService = bootstrapService;
		this.configSanitizer = configSanitizer;
	}

	@Override
	public void run(ApplicationArguments args) {
		BootstrapCommand command = new BootstrapCommand(
				properties.name(),
				properties.timeZone(),
				properties.tenancy().mode(),
				properties.security().password().algorithm(),
				properties.security().bootstrapAdmin().enabled(),
				properties.security().bootstrapAdmin().email(),
				properties.security().bootstrapAdmin().password());
		InitializationResult result;
		try {
			result = bootstrapService.initialize(command);
		} catch (RuntimeException exception) {
			throw new IllegalStateException(
					"JAVARA installation bootstrap failed. Verify required configuration and PostgreSQL availability.",
					exception);
		}
		// Also retries cleanup after a successful database commit if a previous cleanup failed.
		configSanitizer.removePersistedPassword();
		if (result == InitializationResult.INITIALIZED) {
			LOGGER.info("JAVARA installation initialized in {} tenancy mode.", properties.tenancy().mode());
		} else {
			LOGGER.info("JAVARA installation already initialized; stored installation settings were preserved.");
		}
	}
}
