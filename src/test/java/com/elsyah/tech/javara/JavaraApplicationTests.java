package com.elsyah.tech.javara;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import com.elsyah.tech.javara.testsupport.PostgresRedisTestSupport;

@SpringBootTest(properties = {
		"app.security.jwt.signing-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"app.security.bootstrap-admin.enabled=true",
		"app.security.bootstrap-admin.email=bootstrap@example.test",
		"app.security.bootstrap-admin.password=bootstrap-password-123",
		"javara.config.modules-directory=target/test-config/modules"
})
class JavaraApplicationTests extends PostgresRedisTestSupport {

	@Test
	void contextLoads() {
	}

}
