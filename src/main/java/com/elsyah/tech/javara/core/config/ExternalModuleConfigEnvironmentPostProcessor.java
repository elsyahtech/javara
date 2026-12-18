package com.elsyah.tech.javara.core.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

public final class ExternalModuleConfigEnvironmentPostProcessor
		implements EnvironmentPostProcessor, Ordered {

	private static final String MODULE_DIRECTORY_PROPERTY = "javara.config.modules-directory";
	private static final String DEFAULT_MODULE_DIRECTORY = "./config/modules";
	// Listed from lower to higher precedence when multiple modules define the same key.
	private static final List<String> MODULES = List.of(
			"server", "database", "redis", "security", "jwt", "mfa", "smtp", "tenancy", "idp");

	@Override
	public int getOrder() {
		return ConfigDataEnvironmentPostProcessor.ORDER + 1;
	}

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		Path moduleDirectory = Path.of(environment.getProperty(
				MODULE_DIRECTORY_PROPERTY, DEFAULT_MODULE_DIRECTORY)).toAbsolutePath().normalize();
		YamlPropertySourceLoader loader = new YamlPropertySourceLoader();

		for (int index = MODULES.size() - 1; index >= 0; index--) {
			String module = MODULES.get(index);
			Path moduleFile = moduleDirectory.resolve(module + ".yml");
			if (!Files.isRegularFile(moduleFile)) {
				continue;
			}
			try {
				List<PropertySource<?>> propertySources = loader.load(
						"javara-external-module-" + module, new FileSystemResource(moduleFile));
				for (PropertySource<?> propertySource : propertySources) {
					addBeforeEnvironmentVariables(environment, propertySource);
				}
			} catch (IOException exception) {
				throw new IllegalStateException(
						"Could not load external JAVARA configuration module: " + moduleFile, exception);
			}
		}
	}

	private void addBeforeEnvironmentVariables(
			ConfigurableEnvironment environment, PropertySource<?> propertySource) {
		String environmentVariables = "systemEnvironment";
		if (environment.getPropertySources().contains(environmentVariables)) {
			environment.getPropertySources().addBefore(environmentVariables, propertySource);
		} else {
			environment.getPropertySources().addFirst(propertySource);
		}
	}
}
