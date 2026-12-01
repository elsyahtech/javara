package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.dao.DataAccessResourceFailureException;

import com.elsyah.tech.javara.middleware.security.ExternalIdpJwtAuthenticationConverter;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.AuthorizationMode;
import com.elsyah.tech.javara.middleware.security.ExternalIdpProperties.Provider;
import com.elsyah.tech.javara.middleware.tenancy.TenantContextHolder;
import com.elsyah.tech.javara.service.user.ExternalIdentityService;
import com.elsyah.tech.javara.service.user.UserRoleService;

class ExternalIdpJwtAuthenticationConverterTests {
    private static final String ISSUER = "https://issuer.example/tenant";

    @Test
    void resolvesStableIssuerAndSubjectAndLoadsLocalAuthorities() {
        UUID userId = UUID.randomUUID();
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        when(identityService.resolveUserId(ISSUER, "external-subject")).thenReturn(userId);
        when(roleService.authoritiesForUser(userId))
                .thenReturn(List.of(new SimpleGrantedAuthority("users:manage")));

        var converter = converter(
                provider(AuthorizationMode.JAVARA_ROLES, null, null),
                identityService,
                roleService);
        var authentication = converter.convert(jwt(Map.of()));

        assertThat(authentication.getName()).isEqualTo(userId.toString());
        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactly("users:manage");
        assertThat(authentication.getToken().getClaimAsString("javara_user_id"))
                .isEqualTo(userId.toString());
        verify(identityService).resolveUserId(ISSUER, "external-subject");
        verify(roleService).authoritiesForUser(userId);
    }

    @Test
    void mapsOnlyExplicitlyConfiguredClaimValues() {
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        UUID userId = UUID.randomUUID();
        when(identityService.resolveUserId(ISSUER, "external-subject")).thenReturn(userId);

        var converter = converter(
                provider(
                        AuthorizationMode.CLAIMS,
                        "roles",
                        Map.of("javara-admin", List.of("users:manage"))),
                identityService,
                roleService);
        var authentication = converter.convert(jwt(Map.of(
                "roles", List.of("javara-admin", "unmapped-admin"))));

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactly("users:manage");
    }

    @Test
    void javaraRolesAreResolvedAgainWhenTheActiveTenantChanges() {
        UUID userId = UUID.randomUUID();
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        when(identityService.resolveUserId(ISSUER, "external-subject")).thenReturn(userId);
        when(roleService.authoritiesForUser(userId))
                .thenReturn(
                        List.of(new SimpleGrantedAuthority("documents:read")),
                        List.of(new SimpleGrantedAuthority("billing:read")));

        var converter = converter(
                provider(AuthorizationMode.JAVARA_ROLES, null, null),
                identityService,
                roleService);
        try {
            TenantContextHolder.set(new TenantContextHolder.TenantContext(
                    UUID.randomUUID(), "tenant-documents"));
            var documentsAuthentication = converter.convert(jwt(Map.of(
                    "roles", List.of("external-admin"))));
            assertThat(documentsAuthentication.getAuthorities())
                    .extracting("authority")
                    .containsExactly("documents:read");

            TenantContextHolder.set(new TenantContextHolder.TenantContext(
                    UUID.randomUUID(), "tenant-billing"));
            var billingAuthentication = converter.convert(jwt(Map.of(
                    "roles", List.of("external-admin"))));
            assertThat(billingAuthentication.getAuthorities())
                    .extracting("authority")
                    .containsExactly("billing:read");

            verify(roleService, org.mockito.Mockito.times(2)).authoritiesForUser(userId);
        } finally {
            TenantContextHolder.clear();
        }
    }

    @Test
    void rejectsUntrustedIssuerAndServicePrincipalTokens() {
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        var converter = converter(
                provider(AuthorizationMode.JAVARA_ROLES, null, null),
                identityService,
                roleService);

        assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt(Map.of(
                        "iss", "https://untrusted.example/tenant"))));
        assertThrows(
                BadCredentialsException.class,
                () -> converter.convert(jwt(Map.of("principal_type", "service"))));
    }

    @Test
    void rejectsMissingOrBlankSubject() {
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        var converter = converter(
                provider(AuthorizationMode.JAVARA_ROLES, null, null),
                identityService,
                roleService);

        assertThrows(BadCredentialsException.class, () -> converter.convert(jwtWithSubject(null)));
        assertThrows(BadCredentialsException.class, () -> converter.convert(jwtWithSubject(" ")));
    }

    @Test
    void failsAuthenticationWhenLocalAuthoritiesCannotBeLoaded() {
        UUID userId = UUID.randomUUID();
        ExternalIdentityService identityService = mock(ExternalIdentityService.class);
        UserRoleService roleService = mock(UserRoleService.class);
        when(identityService.resolveUserId(ISSUER, "external-subject")).thenReturn(userId);
        when(roleService.authoritiesForUser(userId))
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));

        var converter = converter(
                provider(AuthorizationMode.JAVARA_ROLES, null, null),
                identityService,
                roleService);

        assertThrows(
                AuthenticationServiceException.class,
                () -> converter.convert(jwt(Map.of())));
    }

    private static ExternalIdpJwtAuthenticationConverter converter(
            Provider provider,
            ExternalIdentityService identityService,
            UserRoleService roleService) {
        return new ExternalIdpJwtAuthenticationConverter(
                new ExternalIdpProperties(true, List.of(provider), null),
                identityService,
                roleService);
    }

    private static Provider provider(
            AuthorizationMode mode,
            String authoritiesClaim,
            Map<String, List<String>> authorityMappings) {
        return new Provider(
                "test-idp",
                ISSUER,
                null,
                List.of("javara-api"),
                mode,
                authoritiesClaim,
                authorityMappings,
                null,
                null,
                null);
    }

    private static Jwt jwt(Map<String, Object> additionalClaims) {
        return jwtWithSubject("external-subject", additionalClaims);
    }

    private static Jwt jwtWithSubject(String subject) {
        return jwtWithSubject(subject, Map.of());
    }

    private static Jwt jwtWithSubject(String subject, Map<String, Object> additionalClaims) {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        return Jwt.withTokenValue("signed-test-token")
                .header("alg", "RS256")
                .issuer(ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .claims(claims -> claims.putAll(additionalClaims))
                .build();
    }
}
