# Tutorial: Connect a Spring Boot API to JAVARA JWTs

## What you will do

Set up a small second API from an empty folder, configure JAVARA to publish
its public signing key, and require a JAVARA service token to call the second
API. The second API is called a **child API** because it trusts JAVARA to
issue the token.

**Difficulty:** Advanced | **Time:** About 45-60 minutes, prerequisites ready
**Additional requirements:** JDK 25, Maven, and a local service client with
the `service.read` scope.

## Before you start

- Complete the [first API tutorial](first-api-workflow.md). This tutorial
  uses a local JAVARA server at `http://localhost:8080` in `SINGLE` mode.
- Have JDK 25 and Maven installed. Check them with `java --version` and
  `mvn --version`.
- Complete the [service-client tutorial](service-clients.md) before the final
  test. It creates a local client that can request the `service.read` scope.
- Run commands for JAVARA in its repository root. The new child API will be
  created in a separate folder.

## 1. Configure JAVARA as the token issuer

Open a terminal at the JAVARA repository root and run:

```bash
make jwt-setup
```

For this local test, enter issuer URL `http://localhost:8080` (exactly as
shown, with no trailing slash) and audience `javara-api`. Restart JAVARA
after saving:

```bash
make run
```

Check that JAVARA publishes its public keys:

```bash
curl -i http://localhost:8080/.well-known/jwks.json
```

Expect `200 OK` and a JSON Web Key Set containing a public RSA key and a
`kid` (key ID). The endpoint does not expose JAVARA's private signing key.

## 2. Create the Spring Boot child API

Open a second terminal and create a separate project folder:

```bash
mkdir -p javara-child-api/src/main/java/com/example/childapi
mkdir -p javara-child-api/src/main/resources
cd javara-child-api
```

In VS Code, open the `javara-child-api` folder. Create `pom.xml` in that
folder and paste in:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0
         https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
    <relativePath/>
  </parent>
  <groupId>com.example</groupId>
  <artifactId>javara-child-api</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <properties>
    <java.version>25</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
    </dependency>
  </dependencies>
  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>
</project>
```

Create `src/main/resources/application.yml` and set the child API port:

```yaml
server:
  port: 8090
```

Create `src/main/java/com/example/childapi/ChildApiApplication.java`:

```java
package com.example.childapi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ChildApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChildApiApplication.class, args);
    }
}
```

Create `src/main/java/com/example/childapi/ApiSecurityConfiguration.java`:

```java
package com.example.childapi;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ApiSecurityConfiguration {
    private static final String ISSUER = "http://localhost:8080";
    private static final String JWKS_URI =
            "http://localhost:8080/.well-known/jwks.json";
    private static final String AUDIENCE = "javara-api";

    @Bean
    JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(JWKS_URI)
                .jwsAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> issuerAndTime =
                JwtValidators.createDefaultWithIssuer(ISSUER);
        OAuth2TokenValidator<Jwt> audience = jwt ->
                jwt.getAudience().contains(AUDIENCE)
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(
                                new OAuth2Error(
                                        "invalid_token", "Wrong audience", null));
        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(issuerAndTime, audience));
        return decoder;
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        return http
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/health").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders")
                            .hasAuthority("SCOPE_service.read")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer ->
                        resourceServer.jwt(Customizer.withDefaults()))
                .build();
    }
}
```

This code accepts only tokens with a valid RS256 signature, the exact issuer,
the `javara-api` audience, and the `service.read` scope. The issuer and JWKS
URL must match the values used by `make jwt-setup`. Do not copy JAVARA's
private key into this project.

Create `src/main/java/com/example/childapi/DemoController.java`:

```java
package com.example.childapi;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoController {
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @GetMapping("/api/orders")
    public Map<String, List<String>> orders() {
        return Map.of("orders", List.of("demo-order-1", "demo-order-2"));
    }
}
```

## 3. Start the child API

In the terminal opened at the `javara-child-api` folder, run:

```bash
mvn spring-boot:run
```

Maven may take a few minutes the first time because it downloads project
dependencies. Keep this terminal open. In a third terminal, check the public
health route:

```bash
curl -i http://localhost:8090/health
```

Expect `200 OK` with `{"status":"UP"}`. This route is public; the orders route
is protected.

## 4. Get a token and call the protected route

Follow the [service-client tutorial](service-clients.md) to create a client
with `service.read` and request its access token from JAVARA. Copy the
`access_token` value from that response.

Read the token without putting it into shell history, then call the child
API:

```bash
read -r -s -p "Paste the JAVARA access token: " JAVARA_ACCESS_TOKEN
printf '\n'
printf 'url = "http://localhost:8090/api/orders"\nheader = "Authorization: Bearer %s"\n' \
  "$JAVARA_ACCESS_TOKEN" | curl --config -
unset JAVARA_ACCESS_TOKEN
```

Expect `200 OK` and a JSON response containing two demo orders. This
confirms the child API fetched JAVARA's public key and accepted the token.

To confirm the route is protected, call it without a token:

```bash
curl -i http://localhost:8090/api/orders
```

Expect `401 Unauthorized`. A valid token without `service.read` would return
`403 Forbidden`.

For a real child API, use a stable HTTPS issuer URL and replace the demo route
and data. See the [child API JWT guide](../guide/jwt-integration.md) for Go
and Python examples, key rotation, and additional route scopes.
