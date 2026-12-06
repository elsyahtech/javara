package com.elsyah.tech.javara.unit.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import com.elsyah.tech.javara.entity.user.AuthenticationSource;
import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.projection.user.UserSelectColumn;
import com.elsyah.tech.javara.repository.auth.RefreshTokenRepository;
import com.elsyah.tech.javara.repository.auth.UserSessionRepository;
import com.elsyah.tech.javara.repository.user.UserRepository;
import com.elsyah.tech.javara.request.user.UserRequest;
import com.elsyah.tech.javara.request.user.UserUpdateRequest;
import com.elsyah.tech.javara.request.auth.LoginRequest;
import com.elsyah.tech.javara.service.user.PasswordPolicyService;
import com.elsyah.tech.javara.service.user.UserService;
import com.elsyah.tech.javara.middleware.tenancy.TenantScopeService;
import com.elsyah.tech.javara.middleware.tenancy.TenantRegistrationPolicy;
import com.elsyah.tech.javara.service.user.UserRoleService;
import com.elsyah.tech.javara.service.auth.SuspiciousAuthenticationService;
import com.elsyah.tech.javara.service.auth.SessionRevocationService;
import com.elsyah.tech.javara.service.common.ServiceResult;
import com.elsyah.tech.javara.service.email.EmailNotificationService;
import com.elsyah.tech.javara.service.email.EmailVerificationService;
import com.elsyah.tech.javara.utils.security.PasswordHashService;


/**
 * Unit tests for the {@link UserService} class.
 * These tests focus on the service layer logic, mocking the repository to isolate the service behavior.
 * Each test verifies the expected behavior of the service methods under various scenarios, including success and error conditions.
 * The tests cover user creation, retrieval, updating, and deletion, ensuring that the service correctly handles business logic and interacts with the repository as expected.
 * The tests also validate the service's response structure, including HTTP status codes and messages, to ensure proper API behavior.
 * Note: The repository is mocked to avoid actual database interactions, allowing for focused testing of the service logic.
 * 
 * @author Elmansyah
 * @version 1.0.0
 * @since 2026-11-18
 * @contact https://www.linkedin.com/in/elmansyah
 */
class UserServiceTests {
    private static final Instant NOW = Instant.parse("2026-11-23T12:00:00Z");
    private static final UUID TENANT_ID = UUID.nameUUIDFromBytes("tenant-1".getBytes());

    private static TenantScopeService tenantScopeService() {
        TenantScopeService tenantScopeService = mock(TenantScopeService.class);
        when(tenantScopeService.requireTenantId()).thenReturn(TENANT_ID);
        when(tenantScopeService.isSharedMode()).thenReturn(false);
        return tenantScopeService;
    }

    private static UserService newService(UserRepository repository) {
        return newService(repository, tenantScopeService());
    }

    private static UserService newService(
            UserRepository repository, TenantScopeService tenantScopeService) {
        return new UserService(
                repository,
                new PasswordHashService(),
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService);
    }

    private static UserService newService(
            UserRepository repository,
            PasswordHashService passwordHashService) {
        return new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService());
    }

    private static UserService newService(
            UserRepository repository,
            PasswordHashService passwordHashService,
            EmailNotificationService emailNotificationService,
            EmailVerificationService emailVerificationService) {
        return new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                emailNotificationService,
                emailVerificationService,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService());
    }

    private static PasswordPolicyService allowedPasswordPolicy() {
        PasswordPolicyService passwordPolicyService = mock(PasswordPolicyService.class);
        when(passwordPolicyService.isPasswordAllowed(
                org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        return passwordPolicyService;
    }

    // Verifies that an existing email prevents user creation and repository saves.
    @Test
    void createUserWithExistingEmailReturnsConflictResult() {
        UserRepository repository = mock(UserRepository.class);
        UserRequest request = new UserRequest("existing@example.com", "password123", true);
        when(repository.existsByEmailInIdentityScope("existing@example.com", null)).thenReturn(true);
        UserService service = newService(repository);

        ServiceResult<UserEntity> result = service.createUser(request);

        assertEquals("Email already exists", result.message());
        assertEquals(HttpStatus.CONFLICT, result.status());
        assertNull(result.data());
        verify(repository, never()).save(any());
    }

    @Test
    void createUserRejectsCommonOrBreachedPassword() {
        UserRepository repository = mock(UserRepository.class);
        PasswordPolicyService passwordPolicyService = mock(PasswordPolicyService.class);
        when(passwordPolicyService.isPasswordAllowed("compromised-password")).thenReturn(false);
        UserService service = new UserService(
                repository,
                new PasswordHashService(),
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                passwordPolicyService,
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService());

        ServiceResult<UserEntity> result = service.createUser(
                new UserRequest("new@example.com", "compromised-password", true));

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertEquals(
                "Choose a password that is not commonly used or known to be compromised",
                result.message());
        verifyNoInteractions(repository);
    }

    // Verifies that a unique email creates, saves, and returns a new user entity.
    @Test
    void createUserWithUniqueEmailCreatesAndSavesEntity() {
        UserRepository repository = mock(UserRepository.class);
        UserRequest request = new UserRequest("new@example.com", "password123", false);
        when(repository.existsByEmailInIdentityScope("new@example.com", null)).thenReturn(false);
        when(repository.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        UserService service = newService(repository);

        ServiceResult<UserEntity> result = service.createUser(request);

        ArgumentCaptor<UserEntity> captor = forClass(UserEntity.class);
        verify(repository).saveAndFlush(captor.capture());
        UserEntity created = captor.getValue();
        assertSame(created, result.data());
        assertEquals(HttpStatus.CREATED, result.status());
        assertEquals("User created successfully with id: " + created.getId(), result.message());
        assertNotNull(created.getId());
        assertEquals("new@example.com", created.getEmail());
        assertTrue(created.getPassword().startsWith("{argon2}") );
        assertTrue(created.getIsActive());
    }

    @Test
    void sharedSelfServiceRegistrationUsesTenantIdentityAndRequiresEmailVerification() {
        UserRepository repository = mock(UserRepository.class);
        TenantScopeService tenantScope = tenantScopeService();
        when(tenantScope.isSharedMode()).thenReturn(true);
        when(tenantScope.registrationPolicy())
                .thenReturn(TenantRegistrationPolicy.SELF_SERVICE_VERIFIED);
        when(tenantScope.identityTenantId()).thenReturn(TENANT_ID);
        EmailNotificationService emailNotifications = mock(EmailNotificationService.class);
        when(emailNotifications.isEnabled()).thenReturn(true);
        EmailVerificationService emailVerification = mock(EmailVerificationService.class);
        UserRoleService roles = mock(UserRoleService.class);
        when(repository.existsByEmailInIdentityScope("local@example.com", TENANT_ID))
                .thenReturn(false);
        when(repository.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        UserService service = new UserService(
                repository,
                new PasswordHashService(),
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                allowedPasswordPolicy(),
                roles,
                emailNotifications,
                emailVerification,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScope);

        ServiceResult<UserEntity> result = service.registerUser(
                new UserRequest("local@example.com", "password123", null));

        assertEquals(HttpStatus.CREATED, result.status());
        assertEquals(TENANT_ID, result.data().getIdentityTenantId());
        assertFalse(result.data().isEmailVerified());
        verify(emailVerification).issueRegistrationToken(result.data());
    }

    @Test
    void duplicateRegistrationNotifiesExistingMailboxWithoutChangingThePublicResult() {
        UserRepository repository = mock(UserRepository.class);
        EmailNotificationService emailNotifications = mock(EmailNotificationService.class);
        EmailVerificationService emailVerification = mock(EmailVerificationService.class);
        when(emailNotifications.isEnabled()).thenReturn(true);
        when(repository.existsByEmailInIdentityScope("existing@example.com", null))
                .thenReturn(true);
        UserService service = new UserService(
                repository,
                new PasswordHashService(),
                new SessionRevocationService(
                        mock(UserSessionRepository.class), mock(RefreshTokenRepository.class)),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                emailNotifications,
                emailVerification,
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService());

        ServiceResult<UserEntity> result = service.registerUser(
                new UserRequest("existing@example.com", "password123", null));

        assertEquals(HttpStatus.CONFLICT, result.status());
        assertNull(result.data());
        verify(emailVerification).notifyDuplicateRegistration("existing@example.com");
        verify(repository, never()).save(any());
    }

    @Test
    void sharedRegistrationIsRejectedWhenTenantRequiresAdminInvitation() {
        UserRepository repository = mock(UserRepository.class);
        TenantScopeService tenantScope = tenantScopeService();
        when(tenantScope.isSharedMode()).thenReturn(true);
        when(tenantScope.registrationPolicy()).thenReturn(TenantRegistrationPolicy.ADMIN_INVITE);
        UserService service = newService(repository, tenantScope);

        ServiceResult<UserEntity> result = service.registerUser(
                new UserRequest("member@example.com", "password123", null));

        assertEquals(HttpStatus.FORBIDDEN, result.status());
        verifyNoInteractions(repository);
    }

    // Verifies that user listing returns a stable page and preserves the total count.
    @Test
    void findAllUsersReturnsPageWithTotalCountAndStableSort() {
        UserRepository repository = mock(UserRepository.class);
        UserSelectColumn projection = mock(UserSelectColumn.class);
        Pageable pageable = PageRequest.of(1, 10);
        Pageable orderedPageable = PageRequest.of(1, 10);
        Page<UserSelectColumn> page = new PageImpl<>(List.of(projection), orderedPageable, 21);
        when(repository.findAllTenantUsersPage(TENANT_ID, orderedPageable)).thenReturn(page);

        ServiceResult<Page<UserSelectColumn>> result = newService(repository).findAllUsers(pageable);

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("Users retrieved successfully", result.message());
        assertEquals(1, result.data().getContent().size());
        assertSame(projection, result.data().getContent().get(0));
        assertEquals(21, result.data().getTotalElements());
        assertEquals(3, result.data().getTotalPages());
        assertEquals(1, result.data().getNumber());
        verify(repository).findAllTenantUsersPage(TENANT_ID, orderedPageable);
    }

    // Verifies that an empty collection is a successful page with a zero total.
    @Test
    void findAllUsersReturnsEmptyPageWhenNoUsersExist() {
        UserRepository repository = mock(UserRepository.class);
        Pageable pageable = PageRequest.of(0, 20);
        Pageable orderedPageable = PageRequest.of(0, 20);
        when(repository.findAllTenantUsersPage(TENANT_ID, orderedPageable))
                .thenReturn(new PageImpl<>(List.of(), orderedPageable, 0));

        ServiceResult<Page<UserSelectColumn>> result = newService(repository).findAllUsers(pageable);

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("Users retrieved successfully", result.message());
        assertNotNull(result.data());
        assertTrue(result.data().isEmpty());
        assertEquals(0, result.data().getTotalElements());
        assertEquals(0, result.data().getTotalPages());
        verify(repository).findAllTenantUsersPage(TENANT_ID, orderedPageable);
    }

    @Test
    void findAllUsersRejectsPageSizesOutsideAllowedRange() {
        UserRepository repository = mock(UserRepository.class);
        UserService service = newService(repository);

        ServiceResult<Page<UserSelectColumn>> result =
                service.findAllUsers(PageRequest.of(0, 101));

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertEquals("Page size must be between 1 and 100", result.message());
        assertNull(result.data());
        verifyNoInteractions(repository);
    }

    // Verifies that a user is returned when the repository finds the requested ID.
    @Test
    void findUserByIdReturnsExistingUser() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        when(repository.findMemberById(uuid("user-1"), TENANT_ID)).thenReturn(Optional.of(user));

        ServiceResult<UserEntity> result = newService(repository).findUserById(uuid("user-1"));

        assertSame(user, result.data());
        assertEquals(HttpStatus.OK, result.status());
    }

    // Verifies that a missing user ID produces a not-found service result.
    @Test
    void findUserByIdReturnsNotFoundWhenUserDoesNotExist() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findMemberById(uuid("missing-id"), TENANT_ID)).thenReturn(Optional.empty());

        ServiceResult<UserEntity> result = newService(repository).findUserById(uuid("missing-id"));

        assertEquals(HttpStatus.NOT_FOUND, result.status());
        assertEquals("User not found with id: " + uuid("missing-id"), result.message());
        assertNull(result.data());
    }

    // Verifies that selected-column lookup returns the repository projection.
    @Test
    void findUserByIdWithSelectedColumnsReturnsProjection() {
        UserRepository repository = mock(UserRepository.class);
        UserSelectColumn projection = mock(UserSelectColumn.class);
        when(repository.findMemberByIdWithSelectedColumns(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(projection));

        ServiceResult<UserSelectColumn> result =
                newService(repository).findUserByIdWithSelectedColumns(uuid("user-1"));

        assertSame(projection, result.data());
        assertEquals(HttpStatus.OK, result.status());
    }

    // Verifies that selected-column lookup returns not-found for a missing ID.
    @Test
    void findUserByIdWithSelectedColumnsReturnsNotFoundWhenUserDoesNotExist() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findMemberByIdWithSelectedColumns(uuid("missing-id"), TENANT_ID))
                .thenReturn(Optional.empty());

        ServiceResult<UserSelectColumn> result =
                newService(repository).findUserByIdWithSelectedColumns(uuid("missing-id"));

        assertEquals(HttpStatus.NOT_FOUND, result.status());
        assertEquals("User not found with id: " + uuid("missing-id"), result.message());
    }

    // Verifies that an existing user is updated with all supplied fields and saved.
    @Test
    void updateUserUpdatesFieldsAndSavesUser() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        UserEntity user = new UserEntity();
        user.setEmail("old@example.com");
        PasswordHashService passwordHashService = new PasswordHashService();
        user.setPassword(passwordHashService.encode("oldpassword"));
        user.setIsActive(true);
        UserUpdateRequest request = new UserUpdateRequest(null, false);
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);

        ServiceResult<UserEntity> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService()).updateUser(uuid("user-1"), request);

        assertSame(user, result.data());
        assertEquals(HttpStatus.OK, result.status());
        assertEquals("old@example.com", user.getEmail());
        assertTrue(passwordHashService.matches("oldpassword", user.getPassword()));
        assertFalse(passwordHashService.matches("newpassword", user.getPassword()));
        assertFalse(user.getIsActive());
        assertEquals(NOW, user.getUpdatedAt());
        verify(repository).saveAndFlush(user);
        verify(refreshTokenRepository)
                .revokeActiveTokensForUser(org.mockito.ArgumentMatchers.eq(uuid("user-1")), any());
    }

    // Verifies that changing an email through the user update route is rejected.
    @Test
    void updateUserRequiresDedicatedEmailChangeFlow() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("old@example.com");
        UserUpdateRequest request = new UserUpdateRequest("taken@example.com", true);

        ServiceResult<UserEntity> result = newService(repository).updateUser(uuid("user-1"), request);

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertEquals(
                "Please omit the email field from PUT /api/v1/users/{id}; "
                        + "this endpoint only updates account status. "
                        + "For your own email, use POST /api/v1/auth/email/change. "
                        + "To update another user's email as an admin, use "
                        + "POST /api/v1/admin/users/{userId}/email/change.",
                result.message());
        assertNull(result.data());
        assertEquals("old@example.com", user.getEmail());
        verifyNoInteractions(repository);
    }

    @Test
    void requestEmailChangeRequiresCurrentPassword() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        EmailNotificationService notifications = mock(EmailNotificationService.class);
        EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
        UUID userId = uuid("email-change-user");
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("current@example.com");
        user.setPassword(passwordHashService.encode("current-password"));
        user.setAuthenticationSource(AuthenticationSource.LOCAL);
        user.setIsActive(true);
        when(repository.findMemberByIdForUpdate(userId, TENANT_ID)).thenReturn(Optional.of(user));
        UserService service = newService(
                repository, passwordHashService, notifications, emailVerificationService);

        ServiceResult<Void> result = service.requestEmailChange(
                userId, userId, "wrong-password", "new@example.com", false);

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertEquals("current@example.com", user.getEmail());
        assertNull(user.getPendingEmail());
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    void requestEmailChangeKeepsCurrentEmailUntilConfirmation() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        EmailNotificationService notifications = mock(EmailNotificationService.class);
        EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
        UUID userId = uuid("email-change-user");
        String oldEmail = "current@example.com";
        String newEmail = "new@example.com";
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail(oldEmail);
        user.setPassword(passwordHashService.encode("current-password"));
        user.setAuthenticationSource(AuthenticationSource.LOCAL);
        user.setIsActive(true);
        user.setEmailVerified(true);
        when(repository.findMemberByIdForUpdate(userId, TENANT_ID)).thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);
        when(notifications.isEnabled()).thenReturn(true);
        UserService service = newService(
                repository, passwordHashService, notifications, emailVerificationService);

        ServiceResult<Void> result = service.requestEmailChange(
                userId, userId, "current-password", newEmail, false);

        assertEquals(HttpStatus.ACCEPTED, result.status());
        assertEquals(oldEmail, user.getEmail());
        assertEquals(newEmail, user.getPendingEmail());
        assertEquals(NOW, user.getUpdatedAt());
        verify(repository).saveAndFlush(user);
        verify(emailVerificationService).issueEmailChangeToken(user, newEmail);
    }

    // Verifies that including the unchanged email is also rejected.
    @Test
    void updateRejectsIncludingUnchangedEmail() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("current@example.com");
        UserUpdateRequest request = new UserUpdateRequest("current@example.com", null);

        ServiceResult<UserEntity> result = newService(repository).updateUser(uuid("user-1"), request);

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertTrue(result.message().contains("Please omit the email field"));
        assertNull(result.data());
        verifyNoInteractions(repository);
    }

    @Test
    void updateRejectsEmailFieldExplicitlySetToNull() {
        UserRepository repository = mock(UserRepository.class);
        UserUpdateRequest request = new UserUpdateRequest(null, false);
        request.setEmail(null);

        ServiceResult<UserEntity> result = newService(repository).updateUser(uuid("user-1"), request);

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertTrue(result.message().contains("Please omit the email field"));
        assertNull(result.data());
        verifyNoInteractions(repository);
    }

    @Test
    void updateAllowsStatusChangeWhenEmailIsOmitted() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("current@example.com");
        user.setIsActive(true);
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);

        ServiceResult<UserEntity> result = newService(repository).updateUser(
                uuid("user-1"), new UserUpdateRequest(null, false));

        assertEquals(HttpStatus.OK, result.status());
        assertSame(user, result.data());
        assertFalse(user.getIsActive());
        verify(repository, never()).existsByEmailAndIdNotInIdentityScope(
                any(), any(), any());
        verify(repository).saveAndFlush(user);
    }

    @Test
    void updateRejectsRequestWithoutFields() {
        UserRepository repository = mock(UserRepository.class);

        ServiceResult<UserEntity> result = newService(repository).updateUser(
                uuid("user-1"), new UserUpdateRequest(null, null));

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertEquals("At least one update field is required", result.message());
        verifyNoInteractions(repository);
    }

    @Test
    void profileUpdateDoesNotChangePasswordOrRevokeSessions() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("current@example.com");
        user.setPassword(passwordHashService.encode("samepassword"));
        user.setIsActive(true);
        UserUpdateRequest request = new UserUpdateRequest(null, true);
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);

        ServiceResult<UserEntity> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService()).updateUser(uuid("user-1"), request);

        assertEquals(HttpStatus.OK, result.status());
        assertTrue(passwordHashService.matches("samepassword", user.getPassword()));
        verify(refreshTokenRepository, never()).revokeActiveTokensForUser(any(), any());
    }

    @Test
    void changePasswordRequiresCurrentPasswordAndRevokesSessions() {
        UserRepository repository = mock(UserRepository.class);
        UserSessionRepository userSessionRepository = mock(UserSessionRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        EmailNotificationService emailNotificationService =
                mock(EmailNotificationService.class);
        SuspiciousAuthenticationService suspiciousAuthenticationService =
                mock(SuspiciousAuthenticationService.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("user@example.com");
        user.setPassword(passwordHashService.encode("current-password"));
        user.setIsActive(true);
        when(repository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);

        UserService service = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        userSessionRepository, refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                emailNotificationService,
                mock(EmailVerificationService.class),
                suspiciousAuthenticationService,
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService());
        ServiceResult<Void> result =
                service.changePassword(user.getId(), "current-password", "new-password-123");

        assertEquals(HttpStatus.OK, result.status());
        assertTrue(passwordHashService.matches("new-password-123", user.getPassword()));
        assertFalse(passwordHashService.matches("current-password", user.getPassword()));
        assertEquals(NOW, user.getUpdatedAt());
        verify(userSessionRepository).revokeActiveSessionsForUser(user.getId(), NOW);
        verify(refreshTokenRepository).revokeActiveTokensForUser(user.getId(), NOW);
        verify(repository).saveAndFlush(user);
        verify(emailNotificationService).passwordChanged("user@example.com");
        verify(suspiciousAuthenticationService).securityChange(user, "password was changed");
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPasswordWithoutMutation() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setPassword(passwordHashService.encode("current-password"));
        user.setIsActive(true);
        when(repository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        ServiceResult<Void> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService())
                .changePassword(user.getId(), "incorrect-password", "new-password-123");

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertTrue(passwordHashService.matches("current-password", user.getPassword()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void changePasswordRejectsReusingCurrentPassword() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setPassword(passwordHashService.encode("current-password"));
        user.setIsActive(true);
        when(repository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        ServiceResult<Void> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService())
                .changePassword(user.getId(), "current-password", "current-password");

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void changePasswordRejectsPreviouslyCompromisedPassword() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setPassword(passwordHashService.encode("current-password"));
        user.getCompromisedPasswordHashes()
                .add(passwordHashService.encode("previously-compromised-password"));
        user.setIsActive(true);
        when(repository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));

        ServiceResult<Void> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                allowedPasswordPolicy(),
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService())
                .changePassword(
                        user.getId(),
                        "current-password",
                        "previously-compromised-password");

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertTrue(passwordHashService.matches("current-password", user.getPassword()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    void changePasswordRejectsPasswordInConfiguredDenylist() {
        UserRepository repository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService();
        PasswordPolicyService passwordPolicyService = mock(PasswordPolicyService.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setPassword(passwordHashService.encode("current-password"));
        user.setIsActive(true);
        when(repository.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user));
        when(passwordPolicyService.isPasswordAllowed("known-compromised-password"))
                .thenReturn(false);

        ServiceResult<Void> result = new UserService(
                repository,
                passwordHashService,
                new SessionRevocationService(
                        mock(UserSessionRepository.class), refreshTokenRepository),
                passwordPolicyService,
                mock(UserRoleService.class),
                mock(EmailNotificationService.class),
                mock(EmailVerificationService.class),
                mock(SuspiciousAuthenticationService.class),
                Clock.fixed(NOW, ZoneOffset.UTC),
                tenantScopeService())
                .changePassword(
                        user.getId(),
                        "current-password",
                        "known-compromised-password");

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertTrue(passwordHashService.matches("current-password", user.getPassword()));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(refreshTokenRepository);
    }

    // Verifies that updating a missing user returns not-found without saving.
    @Test
    void updateUserReturnsNotFoundWhenUserDoesNotExist() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findMemberByIdForUpdate(uuid("missing-id"), TENANT_ID))
                .thenReturn(Optional.empty());

        ServiceResult<UserEntity> result =
                newService(repository).updateUser(
                        uuid("missing-id"), new UserUpdateRequest(null, true));

        assertEquals(HttpStatus.NOT_FOUND, result.status());
        assertEquals("User not found with id: " + uuid("missing-id"), result.message());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateUserCannotDisableFinalRoleManager() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("admin@example.com");
        user.setIsActive(true);
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));
        when(repository.hasPermission(uuid("user-1"), "roles:assign", TENANT_ID)).thenReturn(true);
        when(repository.countActiveRoleManagers(TENANT_ID)).thenReturn(1L);

        ServiceResult<UserEntity> result = newService(repository).updateUser(
                uuid("user-1"), new UserUpdateRequest(null, false));

        assertEquals(HttpStatus.CONFLICT, result.status());
        assertEquals("The final role manager cannot be disabled", result.message());
        assertTrue(user.getIsActive());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateUserRejectsPasswordChange() {
        UserRepository repository = mock(UserRepository.class);

        ServiceResult<UserEntity> result = newService(repository).updateUser(
                uuid("user-1"),
                new UserUpdateRequest("user@example.com", true, "unverified-password"));

        assertEquals(HttpStatus.BAD_REQUEST, result.status());
        assertEquals("Use the dedicated password-change endpoint", result.message());
        verifyNoInteractions(repository);
    }

    // Verifies that deletion sets the soft-delete timestamp and saves the user.
    @Test
    void deleteUserSetsDeletedAtAndSavesUser() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));

        ServiceResult<UserEntity> result = newService(repository).deleteUser(uuid("user-1"));

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("User deleted successfully", result.message());
        assertEquals(NOW, user.getDeletedAt());
        verify(repository).saveAndFlush(user);
    }

    @Test
    void deleteUserCannotDeleteFinalRoleManager() {
        UserRepository repository = mock(UserRepository.class);
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        when(repository.findMemberByIdForUpdate(uuid("user-1"), TENANT_ID))
                .thenReturn(Optional.of(user));
        when(repository.hasPermission(uuid("user-1"), "roles:assign", TENANT_ID)).thenReturn(true);
        when(repository.countActiveRoleManagers(TENANT_ID)).thenReturn(1L);

        ServiceResult<UserEntity> result = newService(repository).deleteUser(uuid("user-1"));

        assertEquals(HttpStatus.CONFLICT, result.status());
        assertEquals("The final role manager cannot be deleted", result.message());
        assertNull(user.getDeletedAt());
        verify(repository, never()).saveAndFlush(any());
    }

    // Verifies that deleting a missing user returns not-found without saving.
    @Test
    void deleteUserReturnsNotFoundWhenUserDoesNotExist() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findMemberByIdForUpdate(uuid("missing-id"), TENANT_ID))
                .thenReturn(Optional.empty());

        ServiceResult<UserEntity> result = newService(repository).deleteUser(uuid("missing-id"));

        assertEquals(HttpStatus.NOT_FOUND, result.status());
        assertEquals("User not found with id: " + uuid("missing-id"), result.message());
        verify(repository, never()).saveAndFlush(any());
    }

    // Verifies that valid active-user credentials return the user without rewriting a current hash.
    @Test
    void loginReturnsUserWhenCredentialsAreValid() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("user@example.com");
        user.setPassword(passwordHashService.encode("password123"));
        user.setIsActive(true);
        when(repository.findByEmailForUpdate("user@example.com", null)).thenReturn(Optional.of(user));
        when(repository.hasActiveMembership(user.getId(), TENANT_ID)).thenReturn(true);

        ServiceResult<UserEntity> result = newService(repository, passwordHashService)
                .login(new LoginRequest("user@example.com", "password123"));

        assertEquals(HttpStatus.OK, result.status());
        assertEquals("Login successful", result.message());
        assertSame(user, result.data());
        verify(repository, never()).saveAndFlush(any());
    }

    // Verifies that a valid legacy hash is upgraded to the configured default after login.
    @Test
    void loginUpgradesLegacyPasswordHashAfterSuccessfulAuthentication() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        UserEntity user = new UserEntity();
        user.setId(uuid("user-1"));
        user.setEmail("legacy@example.com");
        user.setPassword("{md5}482c811da5d5b4bc6d497ffa98491e38");
        user.setIsActive(true);
        when(repository.findByEmailForUpdate("legacy@example.com", null)).thenReturn(Optional.of(user));
        when(repository.hasActiveMembership(user.getId(), TENANT_ID)).thenReturn(true);
        when(repository.saveAndFlush(user)).thenReturn(user);

        ServiceResult<UserEntity> result = newService(repository, passwordHashService)
                .login(new LoginRequest("legacy@example.com", "password123"));

        assertEquals(HttpStatus.OK, result.status());
        assertTrue(user.getPassword().startsWith("{argon2}"));
        assertTrue(passwordHashService.matches("password123", user.getPassword()));
        assertNotNull(user.getUpdatedAt());
        verify(repository).saveAndFlush(user);
    }

    // Verifies that invalid credentials use one generic unauthorized result.
    @Test
    void loginRejectsUnknownEmailAndWrongPasswordWithSameResult() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = spy(new PasswordHashService("ARGON2"));
        UserEntity user = new UserEntity();
        user.setEmail("user@example.com");
        user.setPassword(passwordHashService.encode("password123"));
        user.setIsActive(true);
        when(repository.findByEmailForUpdate("user@example.com", null)).thenReturn(Optional.of(user));
        when(repository.findByEmailForUpdate("missing@example.com", null)).thenReturn(Optional.empty());
        UserService service = newService(repository, passwordHashService);

        ServiceResult<UserEntity> unknownEmail =
                service.login(new LoginRequest("missing@example.com", "password123"));
        ServiceResult<UserEntity> wrongPassword =
                service.login(new LoginRequest("user@example.com", "wrong-password"));

        assertEquals(HttpStatus.UNAUTHORIZED, unknownEmail.status());
        assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.status());
        assertEquals("Invalid email or password", unknownEmail.message());
        assertEquals(unknownEmail.message(), wrongPassword.message());
        assertNull(unknownEmail.data());
        assertNull(wrongPassword.data());
        verify(passwordHashService).matchesDummyPassword("password123");
        verify(passwordHashService).matches("wrong-password", user.getPassword());
        verify(repository, never()).saveAndFlush(any());
    }

    // Verifies that inactive accounts cannot log in even when the password is correct.
    @Test
    void loginRejectsInactiveUser() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = spy(new PasswordHashService("ARGON2"));
        UserEntity user = new UserEntity();
        user.setEmail("inactive@example.com");
        user.setPassword(passwordHashService.encode("password123"));
        user.setIsActive(false);
        when(repository.findByEmailForUpdate("inactive@example.com", null)).thenReturn(Optional.of(user));

        ServiceResult<UserEntity> result = newService(repository, passwordHashService)
                .login(new LoginRequest("inactive@example.com", "password123"));

        assertEquals(HttpStatus.UNAUTHORIZED, result.status());
        assertEquals("Invalid email or password", result.message());
        verify(passwordHashService).matches("password123", user.getPassword());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deactivatedUserCannotLoginAndCanLoginAfterReactivation() {
        UserRepository repository = mock(UserRepository.class);
        PasswordHashService passwordHashService = new PasswordHashService("ARGON2");
        UUID userId = uuid("user-1");
        UserEntity user = new UserEntity();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setPassword(passwordHashService.encode("password123"));
        user.setIsActive(true);
        when(repository.findMemberByIdForUpdate(userId, TENANT_ID)).thenReturn(Optional.of(user));
        when(repository.findByEmailForUpdate("user@example.com", null)).thenReturn(Optional.of(user));
        when(repository.hasActiveMembership(userId, TENANT_ID)).thenReturn(true);
        when(repository.saveAndFlush(user)).thenReturn(user);
        UserService service = newService(repository, passwordHashService);

        ServiceResult<UserEntity> deactivated =
                service.updateUser(userId, new UserUpdateRequest(null, false));
        ServiceResult<UserEntity> deniedLogin =
                service.login(new LoginRequest("user@example.com", "password123"));

        assertEquals(HttpStatus.OK, deactivated.status());
        assertFalse(user.getIsActive());
        assertEquals(HttpStatus.UNAUTHORIZED, deniedLogin.status());
        assertNull(deniedLogin.data());

        ServiceResult<UserEntity> reactivated =
                service.updateUser(userId, new UserUpdateRequest(null, true));
        ServiceResult<UserEntity> successfulLogin =
                service.login(new LoginRequest("user@example.com", "password123"));

        assertEquals(HttpStatus.OK, reactivated.status());
        assertTrue(user.getIsActive());
        assertEquals(HttpStatus.OK, successfulLogin.status());
        assertSame(user, successfulLogin.data());
    }

    private static UUID uuid(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8));
    }
}
