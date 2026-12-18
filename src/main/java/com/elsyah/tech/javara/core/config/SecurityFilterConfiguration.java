package com.elsyah.tech.javara.core.config;

import java.util.EnumSet;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.util.pattern.PathPatternParser;
import org.springframework.data.redis.core.StringRedisTemplate;

import tools.jackson.databind.ObjectMapper;

import com.elsyah.tech.javara.core.config.SecurityRouteProperties.PermissionRoute;
import com.elsyah.tech.javara.core.filter.RateLimitFilter;
import com.elsyah.tech.javara.core.filter.RequestIdFilter;
import com.elsyah.tech.javara.core.filter.TenantContextFilter;
import com.elsyah.tech.javara.core.repository.authentication.AuthSessionRepository;
import com.elsyah.tech.javara.core.repository.authorization.MembershipRoleAssignmentRepository;
import com.elsyah.tech.javara.core.repository.authorization.TenantRoleRepository;
import com.elsyah.tech.javara.core.repository.installation.InstallationSettingRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantMembershipRepository;
import com.elsyah.tech.javara.core.repository.tenancy.TenantRepository;
import com.elsyah.tech.javara.core.response.ApiResponse;
import com.elsyah.tech.javara.core.service.security.RateLimitCounter;
import com.elsyah.tech.javara.core.service.security.RedisRateLimitCounter;
import com.elsyah.tech.javara.core.service.security.SessionJwtDecoderFactory;
import com.elsyah.tech.javara.core.service.security.TenantPermissionAuthorizationManager;

import org.springframework.core.io.ResourceLoader;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({
		TenantContextProperties.class, RateLimitProperties.class, SecurityRouteProperties.class})
public class SecurityFilterConfiguration {

	@Bean
	FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration(JavaraProperties properties) {
		RequestIdFilter filter = new RequestIdFilter(properties.web().requestId());
		FilterRegistrationBean<RequestIdFilter> registration = new FilterRegistrationBean<>(filter);
		registration.setName("javaraRequestIdFilter");
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
		registration.setDispatcherTypes(EnumSet.of(
				DispatcherType.REQUEST, DispatcherType.ASYNC, DispatcherType.ERROR));
		registration.setEnabled(properties.web().requestId().enabled());
		return registration;
	}

	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			JavaraProperties properties,
			CorsConfigurationSource corsConfigurationSource,
			AuthenticationEntryPoint authenticationEntryPoint,
			AccessDeniedHandler accessDeniedHandler,
			ObjectProvider<TenantContextFilter> tenantContextFilterProvider,
			ObjectProvider<JwtDecoder> jwtDecoderProvider,
			ObjectProvider<MembershipRoleAssignmentRepository> assignmentRepositoryProvider,
			ObjectProvider<TenantRoleRepository> roleRepositoryProvider,
			ObjectProvider<TenantMembershipRepository> membershipRepositoryProvider,
			SecurityRouteProperties routeProperties,
			TenantContextProperties tenantContextProperties) throws Exception {
		if (!routeProperties.authenticatedPaths().isEmpty()
				&& !properties.features().resourceServer()) {
			throw new IllegalStateException(
					"Authenticated routes require app.features.resource-server=true");
		}
		validateTenantAuthorizationRoutes(routeProperties, tenantContextProperties);
		http
				.cors(cors -> cors.configurationSource(corsConfigurationSource))
				.sessionManagement(session ->
						session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.authorizeHttpRequests(authorize -> {
					authorize.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
							.requestMatchers("/error").permitAll();
					if (!routeProperties.publicPaths().isEmpty()) {
						authorize.requestMatchers(routeProperties.publicPaths().toArray(String[]::new))
								.permitAll();
					}
					if (!routeProperties.permissionRoutes().isEmpty()) {
						MembershipRoleAssignmentRepository assignmentRepository =
								assignmentRepositoryProvider.getIfAvailable();
						TenantRoleRepository roleRepository = roleRepositoryProvider.getIfAvailable();
						TenantMembershipRepository membershipRepository =
								membershipRepositoryProvider.getIfAvailable();
						if (assignmentRepository == null || roleRepository == null
								|| membershipRepository == null) {
							throw new IllegalStateException(
									"Tenant permission routes require authorization repositories");
						}
						routeProperties.permissionRoutes().forEach(route ->
								authorize.requestMatchers(HttpMethod.valueOf(route.method()), route.path())
										.access(new TenantPermissionAuthorizationManager(
												assignmentRepository,
												roleRepository,
												membershipRepository,
												route)));
						routeProperties.permissionRoutes().stream()
								.map(SecurityRouteProperties.PermissionRoute::path)
								.distinct()
								.forEach(path -> authorize.requestMatchers(path).denyAll());
					}
					if (!tenantContextProperties.tenantScopedPaths().isEmpty()) {
						authorize.requestMatchers(tenantContextProperties.tenantScopedPaths()
								.toArray(String[]::new)).denyAll();
					}
					if (!routeProperties.authenticatedPaths().isEmpty()) {
						authorize.requestMatchers(
								routeProperties.authenticatedPaths().toArray(String[]::new)).authenticated();
					}
					authorize.anyRequest().denyAll();
				})
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable);

		TenantContextFilter tenantContextFilter = tenantContextFilterProvider.getIfAvailable();
		if (tenantContextFilter != null) {
			http.addFilterBefore(tenantContextFilter, AuthorizationFilter.class);
		}
		if (!routeProperties.authenticatedPaths().isEmpty()) {
			JwtDecoder jwtDecoder = jwtDecoderProvider.getIfAvailable();
			if (jwtDecoder == null) {
				throw new IllegalStateException(
						"Authenticated routes require a configured JWT decoder and active-session repository");
			}
			if (properties.security().jwt().transport() == JavaraProperties.JwtTransport.COOKIE) {
				http.oauth2ResourceServer(resourceServer -> resourceServer
						.bearerTokenResolver(cookieBearerTokenResolver(
								properties.security().jwt().accessCookieName()))
						.jwt(jwt -> jwt.decoder(jwtDecoder)));
			} else {
				http.oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> jwt.decoder(jwtDecoder)));
			}
		}

		if (properties.security().jwt().transport() == JavaraProperties.JwtTransport.BEARER) {
			http.csrf(AbstractHttpConfigurer::disable);
		} else {
			CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
			csrfTokenRepository.setCookieCustomizer(cookie -> cookie
					.secure(properties.security().jwt().cookieSecure())
					.sameSite(properties.security().jwt().cookieSameSite()));
			http.csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository));
		}

		if (properties.security().headers().enabled()) {
			http.headers(Customizer.withDefaults());
		} else {
			http.headers(AbstractHttpConfigurer::disable);
		}

		return http.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(JavaraProperties properties) {
		JavaraProperties.Cors configured = properties.web().cors();
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		if (configured.enabled()) {
			CorsConfiguration cors = new CorsConfiguration();
			cors.setAllowedOrigins(configured.allowedOrigins());
			cors.setAllowedMethods(configured.allowedMethods());
			cors.setAllowedHeaders(configured.allowedHeaders());
			cors.setExposedHeaders(configured.exposedHeaders());
			cors.setAllowCredentials(configured.allowCredentials());
			cors.setMaxAge(configured.maxAgeSeconds());
			source.registerCorsConfiguration("/**", cors);
		}
		return source;
	}

	@Bean
	AuthenticationEntryPoint apiAuthenticationEntryPoint(ObjectMapper objectMapper) {
		return (request, response, exception) -> writeError(
				objectMapper, response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED");
	}

	@Bean
	AccessDeniedHandler apiAccessDeniedHandler(ObjectMapper objectMapper) {
		return (request, response, exception) -> {
			if (Boolean.TRUE.equals(request.getAttribute(
					TenantPermissionAuthorizationManager.BACKEND_FAILURE_ATTRIBUTE))) {
				writeError(objectMapper, response, HttpStatus.SERVICE_UNAVAILABLE,
						"AUTHORIZATION_UNAVAILABLE");
				return;
			}
			writeError(objectMapper, response, HttpStatus.FORBIDDEN, "ACCESS_DENIED");
		};
	}

	@Bean
	@ConditionalOnProperty(name = "app.features.rate-limiting", havingValue = "true", matchIfMissing = true)
	RateLimitCounter rateLimitCounter(StringRedisTemplate redisTemplate) {
		return new RedisRateLimitCounter(redisTemplate);
	}

	@Bean
	@ConditionalOnProperty(name = "app.features.rate-limiting", havingValue = "true", matchIfMissing = true)
	RateLimitFilter rateLimitFilter(
			RateLimitCounter counter,
			ObjectMapper objectMapper,
			RateLimitProperties properties,
			JavaraProperties javaraProperties) {
		return new RateLimitFilter(
				counter,
				objectMapper,
				properties,
				javaraProperties.server(),
				javaraProperties.features().rateLimiting());
	}

	@Bean
	@ConditionalOnExpression(
			"'${app.features.resource-server:true}' == 'true' "
					+ "and '${app.security.routes.authenticated-paths[0]:}' != ''")
	@ConditionalOnBean(AuthSessionRepository.class)
	@ConditionalOnMissingBean(JwtDecoder.class)
	JwtDecoder javaraJwtDecoder(
			JavaraProperties properties,
			ResourceLoader resourceLoader,
			AuthSessionRepository authSessionRepository) {
		return SessionJwtDecoderFactory.create(
				properties.security().jwt(), resourceLoader, authSessionRepository);
	}

	@Bean
	@ConditionalOnBean(RateLimitFilter.class)
	FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
			RateLimitFilter filter, JavaraProperties properties) {
		FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(filter);
		registration.setName("javaraRateLimitFilter");
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
		registration.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST));
		registration.setEnabled(properties.features().rateLimiting());
		return registration;
	}

	@Bean
	@ConditionalOnExpression("'${app.security.tenant-context.tenant-scoped-paths[0]:}' != ''")
	TenantContextFilter tenantContextFilter(
			InstallationSettingRepository installationSettingRepository,
			TenantRepository tenantRepository,
			TenantMembershipRepository tenantMembershipRepository,
			ObjectMapper objectMapper,
			TenantContextProperties properties) {
		return new TenantContextFilter(
				installationSettingRepository, tenantRepository, tenantMembershipRepository,
				objectMapper, properties);
	}

	@Bean
	@ConditionalOnBean(TenantContextFilter.class)
	FilterRegistrationBean<TenantContextFilter> tenantContextFilterRegistration(
			TenantContextFilter filter) {
		FilterRegistrationBean<TenantContextFilter> registration = new FilterRegistrationBean<>(filter);
		registration.setName("javaraTenantContextFilter");
		registration.setEnabled(false);
		return registration;
	}

	private static void writeError(
			ObjectMapper objectMapper,
			jakarta.servlet.http.HttpServletResponse response,
			HttpStatus status,
			String code) throws java.io.IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(java.nio.charset.StandardCharsets.UTF_8.name());
		objectMapper.writeValue(response.getOutputStream(), ApiResponse.failure(status, code));
	}

	private static void validateTenantAuthorizationRoutes(
			SecurityRouteProperties routes, TenantContextProperties tenantContext) {
		for (String publicPath : routes.publicPaths()) {
			boolean tenantScoped = tenantContext.tenantScopedPaths().stream()
					.map(PathPatternParser.defaultInstance::parse)
					.anyMatch(pattern -> pattern.matches(PathContainer.parsePath(publicPath)));
			if (tenantScoped) {
				throw new IllegalStateException(
						"Tenant-scoped routes cannot be configured as public");
			}
		}
		for (SecurityRouteProperties.PermissionRoute route : routes.permissionRoutes()) {
			String samplePath = route.path().replaceAll("\\{[^/]+\\}", "scope-check")
					.replace("**", "scope-check").replace("*", "scope-check");
			boolean tenantScoped = tenantContext.tenantScopedPaths().stream()
					.map(PathPatternParser.defaultInstance::parse)
					.anyMatch(pattern -> pattern.matches(PathContainer.parsePath(samplePath)));
			if (!tenantScoped) {
				throw new IllegalStateException(
						"Permission routes must be included in tenant-scoped-paths");
			}
		}
	}

	private static BearerTokenResolver cookieBearerTokenResolver(String cookieName) {
		return request -> {
			jakarta.servlet.http.Cookie[] cookies = request.getCookies();
			if (cookies == null) {
				return null;
			}
			String token = null;
			for (jakarta.servlet.http.Cookie cookie : cookies) {
				if (cookieName.equals(cookie.getName())) {
					if (token != null) {
						throw new org.springframework.security.oauth2.server.resource.InvalidBearerTokenException(
								"Multiple access token cookies are not allowed");
					}
					token = cookie.getValue();
				}
			}
			return token;
		};
	}
}
