package com.elsyah.tech.javara.unit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.security.ServiceAuthProperties;
import com.elsyah.tech.javara.middleware.security.ServiceClientTokenRevision;
import com.elsyah.tech.javara.request.auth.UpdateServiceClientRequest;
import com.elsyah.tech.javara.service.auth.ServiceClientService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class ServiceClientServiceTests {
    private static final Instant NOW = Instant.parse("2026-12-07T00:00:00Z");
    private static final String CLIENT_ID = "svc_test-client";
    private static final String STORED_SECRET = "$2a$stored-secret-hash";

    @Test
    void scopeUpdatePreservesSecretAndImmediatelyAdvancesTokenRevision() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = jdbcForClient();
        RegisteredClient existing = client("inventory sync", Set.of("service.read"), 0L);
        when(repository.findByClientId(CLIENT_ID)).thenReturn(existing);

        var response = service(repository, jdbcTemplate).update(
                CLIENT_ID,
                new UpdateServiceClientRequest("updated inventory sync", Set.of("service.write")));

        ArgumentCaptor<RegisteredClient> saved = ArgumentCaptor.forClass(RegisteredClient.class);
        verify(repository).save(saved.capture());
        RegisteredClient updated = saved.getValue();
        assertThat(updated.getClientName()).isEqualTo("updated inventory sync");
        assertThat(updated.getScopes()).containsExactly("service.write");
        assertThat(updated.getClientSecret()).isEqualTo(STORED_SECRET);
        assertThat(ServiceClientTokenRevision.current(updated)).isEqualTo(1L);
        assertThat(ServiceClientTokenRevision.matches(updated, 0L)).isFalse();
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.scopes()).containsExactly("service.write");
    }

    @Test
    void nameOnlyUpdateKeepsExistingScopesAndTokenRevision() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = jdbcForClient();
        RegisteredClient existing = client("inventory sync", Set.of("service.read"), 2L);
        when(repository.findByClientId(CLIENT_ID)).thenReturn(existing);

        service(repository, jdbcTemplate).update(
                CLIENT_ID,
                new UpdateServiceClientRequest("renamed inventory sync", Set.of("service.read")));

        ArgumentCaptor<RegisteredClient> saved = ArgumentCaptor.forClass(RegisteredClient.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getClientName()).isEqualTo("renamed inventory sync");
        assertThat(saved.getValue().getScopes()).containsExactly("service.read");
        assertThat(ServiceClientTokenRevision.current(saved.getValue())).isEqualTo(2L);
    }

    @Test
    void updateRejectsScopesOutsideTheConfiguredAllowlist() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = jdbcForClient();
        when(repository.findByClientId(CLIENT_ID))
                .thenReturn(client("inventory sync", Set.of("service.read"), 0L));

        assertThatThrownBy(() -> service(repository, jdbcTemplate).update(
                CLIENT_ID,
                new UpdateServiceClientRequest("invalid update", Set.of("service.admin"))))
                .isInstanceOf(ApiException.class)
                .extracting("httpStatus")
                .isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateRejectsWriteScopeWhenTheFeatureFlagIsDisabled() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = jdbcForClient();
        when(repository.findByClientId(CLIENT_ID))
                .thenReturn(client("inventory sync", Set.of("service.read"), 0L));
        ServiceClientService service = service(
                repository,
                jdbcTemplate,
                new ServiceAuthProperties(
                        true,
                        Duration.ofMinutes(5),
                        Set.of("service.read", "service.write"),
                        false));

        assertThatThrownBy(() -> service.update(
                CLIENT_ID,
                new UpdateServiceClientRequest("write disabled", Set.of("service.write"))))
                .isInstanceOf(ApiException.class)
                .extracting("httpStatus")
                .isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void updateReturnsNotFoundForUnknownClient() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

        assertThatThrownBy(() -> service(repository, jdbcTemplate).update(
                CLIENT_ID,
                new UpdateServiceClientRequest("unknown", Set.of("service.read"))))
                .isInstanceOf(ApiException.class)
                .extracting("httpStatus")
                .isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
    }

    @Test
    void updatePreservesRevokedStateAndRotateCannotReactivateClient() {
        RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
        JdbcTemplate jdbcTemplate = jdbcForClient();
        RegisteredClient revoked = RegisteredClient.from(
                        client("inventory sync", Set.of("service.read"), 0L))
                .clientSecretExpiresAt(NOW.minusSeconds(1))
                .build();
        when(repository.findByClientId(CLIENT_ID)).thenReturn(revoked);
        ServiceClientService service = service(repository, jdbcTemplate);

        var response = service.update(
                CLIENT_ID,
                new UpdateServiceClientRequest("renamed revoked client", Set.of("service.write")));

        assertThat(response.status()).isEqualTo("REVOKED");
        ArgumentCaptor<RegisteredClient> saved = ArgumentCaptor.forClass(RegisteredClient.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getClientSecretExpiresAt()).isEqualTo(NOW.minusSeconds(1));

        assertThatThrownBy(() -> service.rotate(CLIENT_ID))
                .isInstanceOf(ApiException.class)
                .extracting("httpStatus")
                .isEqualTo(org.springframework.http.HttpStatus.CONFLICT);
    }

    private static JdbcTemplate jdbcForClient() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq(CLIENT_ID)))
                .thenReturn(List.of("internal-id"));
        return jdbcTemplate;
    }

    private static ServiceClientService service(
            RegisteredClientRepository repository, JdbcTemplate jdbcTemplate) {
        return service(
                repository,
                jdbcTemplate,
                new ServiceAuthProperties(
                        true,
                        Duration.ofMinutes(5),
                        Set.of("service.read"),
                        true));
    }

    private static ServiceClientService service(
            RegisteredClientRepository repository,
            JdbcTemplate jdbcTemplate,
            ServiceAuthProperties properties) {
        return new ServiceClientService(
                repository,
                jdbcTemplate,
                mock(PasswordHashService.class),
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static RegisteredClient client(String name, Set<String> scopes, long revision) {
        return RegisteredClient.withId("internal-id")
                .clientId(CLIENT_ID)
                .clientIdIssuedAt(NOW)
                .clientSecret(STORED_SECRET)
                .clientName(name)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scopes(clientScopes -> clientScopes.addAll(scopes))
                .clientSettings(ClientSettings.builder()
                        .setting(ServiceClientTokenRevision.SETTING, Long.toString(revision))
                        .build())
                .tokenSettings(TokenSettings.builder().build())
                .build();
    }
}
