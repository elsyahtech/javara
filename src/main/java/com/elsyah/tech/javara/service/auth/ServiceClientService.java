package com.elsyah.tech.javara.service.auth;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.exception.ApiException;
import com.elsyah.tech.javara.middleware.security.ServiceAuthProperties;
import com.elsyah.tech.javara.middleware.security.ServiceClientTokenRevision;
import com.elsyah.tech.javara.request.auth.CreateServiceClientRequest;
import com.elsyah.tech.javara.request.auth.UpdateServiceClientRequest;
import com.elsyah.tech.javara.response.auth.ProvisionedServiceClientResponse;
import com.elsyah.tech.javara.response.auth.ServiceClientSummaryResponse;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

/**
 * Service class for handling service client provisioning and management.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-29
 * @contact: https://www.linkedin.com/in/elmansyah
 */
@Service
@ConditionalOnProperty(
        prefix = "app.security.service-auth",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ServiceClientService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RegisteredClientRepository clients;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordHashService passwordHashService;
    private final ServiceAuthProperties properties;
    private final Clock clock;

    public ServiceClientService(
            RegisteredClientRepository clients,
            JdbcTemplate jdbcTemplate,
            PasswordHashService passwordHashService,
            ServiceAuthProperties properties,
            Clock clock) {
        this.clients = clients;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordHashService = passwordHashService;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ServiceClientSummaryResponse> findAll(Pageable pageable) {
        var clientSummaries = jdbcTemplate.query(
                """
                SELECT client_id, client_name, client_id_issued_at,
                       client_secret_expires_at, scopes
                FROM javara_oauth2_registered_client
                ORDER BY client_id_issued_at DESC, client_id ASC
                LIMIT ? OFFSET ?
                """,
                (resultSet, rowNumber) -> {
                    var secretExpiresAtTimestamp = resultSet.getTimestamp("client_secret_expires_at");
                    Instant secretExpiresAt = secretExpiresAtTimestamp == null
                            ? null
                            : secretExpiresAtTimestamp.toInstant();
                    Set<String> scopes = Arrays.stream(resultSet.getString("scopes").split(","))
                            .filter(scope -> !scope.isBlank())
                            .collect(Collectors.toCollection(TreeSet::new));
                    return new ServiceClientSummaryResponse(
                            resultSet.getString("client_id"),
                            resultSet.getString("client_name"),
                            scopes,
                            resultSet.getTimestamp("client_id_issued_at").toInstant(),
                            clientStatus(secretExpiresAt));
                },
                pageable.getPageSize(),
                pageable.getOffset());
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM javara_oauth2_registered_client",
                Long.class);
        return new PageImpl<>(clientSummaries, pageable, total == null ? 0 : total);
    }

    @Transactional
    public ServiceClientSummaryResponse update(String clientId, UpdateServiceClientRequest request) {
        RegisteredClient existing = requireClientForUpdate(clientId);
        Set<String> scopes = validatedScopes(request.scopes());
        boolean scopesChanged = !existing.getScopes().equals(scopes);
        long revision = scopesChanged
                ? ServiceClientTokenRevision.next(existing)
                : ServiceClientTokenRevision.current(existing);
        var clientSettings = ClientSettings.withSettings(existing.getClientSettings().getSettings())
                .setting(ServiceClientTokenRevision.SETTING, Long.toString(revision))
                .build();
        RegisteredClient updated = copy(existing)
                .clientName(request.name().trim())
                .scopes(existingScopes -> {
                    existingScopes.clear();
                    existingScopes.addAll(scopes);
                })
                .clientSettings(clientSettings)
                .build();
        clients.save(updated);
        return new ServiceClientSummaryResponse(
                updated.getClientId(),
                updated.getClientName(),
                new TreeSet<>(updated.getScopes()),
                updated.getClientIdIssuedAt(),
                clientStatus(updated.getClientSecretExpiresAt()));
    }

    @Transactional
    public ProvisionedServiceClientResponse provision(CreateServiceClientRequest request) {
        Set<String> scopes = validatedScopes(request.scopes());
        String clientId = "svc_" + randomValue(18);
        String secret = randomValue(32);
        Instant createdAt = clock.instant();
        RegisteredClient client = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId(clientId)
                .clientIdIssuedAt(createdAt)
                .clientSecret(passwordHashService.bcryptEncoder().encode(secret))
                .clientName(request.name().trim())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scopes(registeredClient -> registeredClient.addAll(scopes))
                .clientSettings(ClientSettings.builder().build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(properties.accessTokenTtl())
                        .build())
                .build();
        clients.save(client);
        return secretResponse(client, secret);
    }

    @Transactional
    public ProvisionedServiceClientResponse rotate(String clientId) {
        RegisteredClient existing = requireClientForUpdate(clientId);
        if (isRevoked(existing)) {
            throw new ApiException("Revoked service clients cannot be rotated", HttpStatus.CONFLICT);
        }
        String secret = randomValue(32);
        RegisteredClient rotated = copy(existing)
                .clientSecret(passwordHashService.bcryptEncoder().encode(secret))
                .clientSecretExpiresAt(null)
                .build();
        clients.save(rotated);
        return secretResponse(rotated, secret);
    }

    @Transactional
    public void revoke(String clientId) {
        RegisteredClient existing = requireClientForUpdate(clientId);
        RegisteredClient revoked = copy(existing)
                .clientSecret(passwordHashService.bcryptEncoder().encode(randomValue(32)))
                .clientSecretExpiresAt(clock.instant())
                .build();
        clients.save(revoked);
    }

    private RegisteredClient requireClient(String clientId) {
        RegisteredClient client = clients.findByClientId(clientId);
        if (client == null) {
            throw new ApiException("Service client was not found", HttpStatus.NOT_FOUND);
        }
        return client;
    }

    private RegisteredClient requireClientForUpdate(String clientId) {
        jdbcTemplate.queryForList(
                """
                SELECT id
                FROM javara_oauth2_registered_client
                WHERE client_id = ?
                FOR UPDATE
                """,
                String.class,
                clientId);
        return requireClient(clientId);
    }

    private Set<String> validatedScopes(Set<String> requested) {
        if (requested == null || requested.isEmpty()
                || !properties.allowedScopes().containsAll(requested)) {
            throw new ApiException("Requested scopes are not allowed", HttpStatus.BAD_REQUEST);
        }
        return Set.copyOf(new TreeSet<>(requested));
    }

    private String clientStatus(Instant secretExpiresAt) {
        return isRevoked(secretExpiresAt) ? "REVOKED" : "ACTIVE";
    }

    private boolean isRevoked(RegisteredClient client) {
        return isRevoked(client.getClientSecretExpiresAt());
    }

    private boolean isRevoked(Instant secretExpiresAt) {
        return secretExpiresAt != null && !secretExpiresAt.isAfter(clock.instant());
    }

    private ProvisionedServiceClientResponse secretResponse(RegisteredClient client, String secret) {
        return new ProvisionedServiceClientResponse(
                client.getClientId(),
                secret,
                client.getClientName(),
                client.getScopes(),
                client.getClientIdIssuedAt());
    }

    private static RegisteredClient.Builder copy(RegisteredClient client) {
        return RegisteredClient.from(client);
    }

    private static String randomValue(int byteCount) {
        byte[] bytes = new byte[byteCount];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
