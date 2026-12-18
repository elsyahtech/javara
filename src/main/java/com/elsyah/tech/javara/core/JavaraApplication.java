package com.elsyah.tech.javara.core;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
		"com.elsyah.tech.javara.core",
		"com.elsyah.tech.javara.app"
})
@ConfigurationPropertiesScan(basePackages = {
		"com.elsyah.tech.javara.core",
		"com.elsyah.tech.javara.app"
})
@EntityScan(basePackages = {
		"com.elsyah.tech.javara.core.entity",
		"com.elsyah.tech.javara.app.entity"
})
@EnableJpaRepositories(basePackages = {
		"com.elsyah.tech.javara.core.repository",
		"com.elsyah.tech.javara.app.repository"
})
public class JavaraApplication {

	public static void main(String[] args) {
		SpringApplication.run(JavaraApplication.class, args);
	}

}
