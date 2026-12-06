package com.elsyah.tech.javara.unit.middleware.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;

import com.elsyah.tech.javara.middleware.security.ServiceClientTokenRevision;

class ServiceClientTokenRevisionTests {
    @Test
    void acceptsLegacyTokensOnlyUntilTheClientScopesAreChanged() {
        RegisteredClient client = client(ClientSettings.builder().build());

        assertThat(ServiceClientTokenRevision.current(client)).isZero();
        assertThat(ServiceClientTokenRevision.matches(client, null)).isTrue();

        RegisteredClient updated = RegisteredClient.from(client)
                .clientSettings(ClientSettings.builder()
                        .setting(ServiceClientTokenRevision.SETTING, "1")
                        .build())
                .build();

        assertThat(ServiceClientTokenRevision.matches(updated, null)).isFalse();
        assertThat(ServiceClientTokenRevision.matches(updated, 0L)).isFalse();
        assertThat(ServiceClientTokenRevision.matches(updated, 1L)).isTrue();
        assertThat(ServiceClientTokenRevision.matches(updated, "1")).isFalse();
    }

    @Test
    void revisionIncrementsFromExistingClientSetting() {
        RegisteredClient client = client(ClientSettings.builder()
                .setting(ServiceClientTokenRevision.SETTING, "4")
                .build());

        assertThat(ServiceClientTokenRevision.next(client)).isEqualTo(5L);
    }

    private static RegisteredClient client(ClientSettings clientSettings) {
        return RegisteredClient.withId("internal-id")
                .clientId("svc_revision-test")
                .clientIdIssuedAt(Instant.EPOCH)
                .clientSecret("encoded-secret")
                .clientName("revision test")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scope("service.read")
                .clientSettings(clientSettings)
                .tokenSettings(TokenSettings.builder().build())
                .build();
    }
}
