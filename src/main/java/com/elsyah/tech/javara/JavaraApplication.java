package com.elsyah.tech.javara;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JavaraApplication {

	public static void main(String[] args) {
		SpringApplication.run(JavaraApplication.class, args);
	}

}
