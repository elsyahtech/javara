package com.elsyah.tech.javara.unit.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.entity.auth.UserSessionEntity;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.middleware.security.SessionProperties;
import com.elsyah.tech.javara.repository.auth.UserSessionRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.response.auth.SessionResponse;
import com.elsyah.tech.javara.service.auth.SessionManagementService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.common.ServiceResult;
import com.elsyah.tech.javara.utils.security.PasswordHashService;

class SessionManagementServiceTests {
    private static final Instant NOW = Instant.parse("2026-12-07T02:05:00Z");

    @Test
    void listSessionsFiltersActiveRowsAndMarksCurrentSession() {
        UUID userId = UUID.randomUUID();
        UUID currentSessionId = UUID.randomUUID();
        UserSessionRepository sessionRepository = mock(UserSessionRepository.class);
        SessionRevocationService revocationService = mock(SessionRevocationService.class);
        SessionProperties properties = new SessionProperties(true, null, null, null, null);
        UserSessionEntity current = session(currentSessionId, NOW.minusSeconds(120));
        UserSessionEntity other = session(UUID.randomUUID(), NOW.minusSeconds(240));
        when(sessionRepository.findActiveSessions(
                        userId, NOW, true, NOW.minusSeconds(900)))
                .thenReturn(List.of(current, other));

        SessionManagementService service = new SessionManagementService(
                sessionRepository,
                revocationService,
                mock(UserRepository.class),
                new PasswordHashService(),
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC));

        List<SessionResponse> sessions =
                service.listSessions(userId, currentSessionId);

        assertEquals(2, sessions.size());
        assertTrue(sessions.get(0).current());
        assertFalse(sessions.get(1).current());
        assertEquals(currentSessionId, sessions.get(0).sessionId());
    }

    @Test
    void terminateSessionRequiresPasswordAndRevokeOneSession() {
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UserRepository userRepository = mock(UserRepository.class);
        SessionRevocationService revocationService = mock(SessionRevocationService.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        UserEntity user = activeUser(userId, passwordHashService, "current-password");
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(revocationService.revokeSession(sessionId, userId, NOW)).thenReturn(1);

        SessionManagementService service = service(
                userRepository, revocationService, passwordHashService);

        ServiceResult<Integer> wrong =
                service.terminateSession(userId, sessionId, "wrong-password");
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.status());
        verify(revocationService, never())
                .revokeSession(any(), any(), any());

        ServiceResult<Integer> result =
                service.terminateSession(userId, sessionId, "current-password");
        assertEquals(HttpStatus.OK, result.status());
        assertEquals(1, result.data());
        verify(revocationService).revokeSession(sessionId, userId, NOW);
    }

    @Test
    void terminateAllSessionsRequiresPasswordThenRevokesAll() {
        UUID userId = UUID.randomUUID();
        UserRepository userRepository = mock(UserRepository.class);
        SessionRevocationService revocationService = mock(SessionRevocationService.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(
                activeUser(userId, passwordHashService, "current-password")));
        when(revocationService.revokeAllForUser(userId, NOW)).thenReturn(3);

        SessionManagementService service = service(
                userRepository, revocationService, passwordHashService);

        ServiceResult<Integer> wrong =
                service.terminateAllSessions(userId, "wrong-password");
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.status());
        verify(revocationService, never()).revokeAllForUser(any(), any());

        ServiceResult<Integer> result =
                service.terminateAllSessions(userId, "current-password");
        assertEquals(HttpStatus.OK, result.status());
        assertEquals(3, result.data());
        verify(revocationService).revokeAllForUser(userId, NOW);
    }

    @Test
    void administratorTerminationRequiresAdministratorPasswordAndTargetExists() {
        UUID administratorId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        UserRepository userRepository = mock(UserRepository.class);
        SessionRevocationService revocationService = mock(SessionRevocationService.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        when(userRepository.findByIdForUpdate(administratorId)).thenReturn(Optional.of(
                activeUser(administratorId, passwordHashService, "admin-password")));
        when(userRepository.findByIdForUpdate(targetUserId)).thenReturn(Optional.of(
                activeUser(targetUserId, passwordHashService, "target-password")));
        when(revocationService.revokeAllForUser(targetUserId, NOW)).thenReturn(2);

        SessionManagementService service = service(
                userRepository, revocationService, passwordHashService);

        ServiceResult<Integer> wrong =
                service.terminateUserSessions(
                        administratorId, targetUserId, "wrong-password");
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.status());
        verify(revocationService, never()).revokeAllForUser(any(), any());

        ServiceResult<Integer> result =
                service.terminateUserSessions(
                        administratorId, targetUserId, "admin-password");
        assertEquals(HttpStatus.OK, result.status());
        assertEquals(2, result.data());
        verify(revocationService).revokeAllForUser(targetUserId, NOW);
    }

    private SessionManagementService service(
            UserRepository userRepository,
            SessionRevocationService revocationService,
            PasswordHashService passwordHashService) {
        return new SessionManagementService(
                mock(UserSessionRepository.class),
                revocationService,
                userRepository,
                passwordHashService,
                new SessionProperties(true, null, null, null, null),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static UserEntity activeUser(
            UUID userId,
            PasswordHashService passwordHashService,
            String password) {
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setPassword(passwordHashService.encode(password));
        user.setIsActive(true);
        return user;
    }

    private static UserSessionEntity session(UUID sessionId, Instant startedAt) {
        UserSessionEntity session = new UserSessionEntity();
        session.setId(sessionId);
        session.setStartedAt(startedAt);
        session.setLastActivityAt(startedAt.plusSeconds(30));
        session.setExpiresAt(NOW.plusSeconds(3600));
        return session;
    }
}
