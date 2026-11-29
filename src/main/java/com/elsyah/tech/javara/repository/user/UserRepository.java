package com.elsyah.tech.javara.repository.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import com.elsyah.tech.javara.entity.user.UserEntity;
import com.elsyah.tech.javara.projection.user.UserSelectColumn;

/**
 * UserRepository is a Spring Data JPA repository interface for managing UserEntity objects.
 * It extends JpaRepository, providing CRUD operations and additional query methods.
 * @author Elmansyah
 * @version 1.0.0
 * @since 2026-11-18
 * @contact https://www.linkedin.com/in/elmansyah
 */
public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    /**
     * findByIdForUpdate retrieves a user entity by its ID with a pessimistic write lock.
     * This method is used to ensure that the user entity is locked for update, preventing other
     * transactions from modifying it until the current transaction is complete.
     *
     * @param email the email to check
     * @param id the ID to exclude from the check
     * @return true if another user uses the email, false otherwise
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserEntity u WHERE u.id = :id")
    Optional<UserEntity> findByIdForUpdate(@Param("id") UUID id);

    /**
     * findByEmailForUpdate retrieves a user entity by its email with a pessimistic write lock.
     * This method is used to ensure that the user entity is locked for update, preventing other
     * transactions from modifying it until the current transaction is complete.
     *
     * @param email the email of the user to find
     * @return an Optional containing the UserEntity if found, or empty if not found
     */

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT u FROM UserEntity u
            WHERE u.email = :email
              AND ((:identityTenantId IS NULL AND u.identityTenantId IS NULL)
                   OR u.identityTenantId = :identityTenantId)
            """)
    Optional<UserEntity> findByEmailForUpdate(
            @Param("email") String email,
            @Param("identityTenantId") UUID identityTenantId);

    /**
     * Checks if a user exists with the given email.
     *
     * @param email the email to check for existence
     * @return true if a user with the given email exists, false otherwise
     */
    @Query(
            value = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM javara_users
                        WHERE email = :email
                          AND identity_tenant_id IS NOT DISTINCT FROM :identityTenantId
                          AND deleted_at IS NULL
                    )
                    """,
            nativeQuery = true)
    boolean existsByEmailInIdentityScope(
            @Param("email") String email,
            @Param("identityTenantId") UUID identityTenantId);

    /**
     * Checks whether another active user already uses the given email.
     *
     * @param email the email to check
     * @param id the ID to exclude from the check
     * @return true if another user uses the email, false otherwise
     */
    @Query(
            value = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM javara_users
                        WHERE email = :email
                          AND identity_tenant_id IS NOT DISTINCT FROM :identityTenantId
                          AND id <> :id
                          AND deleted_at IS NULL
                    )
                    """,
            nativeQuery = true)
    boolean existsByEmailAndIdNotInIdentityScope(
            @Param("email") String email,
            @Param("id") UUID id,
            @Param("identityTenantId") UUID identityTenantId);

    @Query(
            value = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM javara_users
                        WHERE pending_email = :pendingEmail
                          AND identity_tenant_id IS NOT DISTINCT FROM :identityTenantId
                          AND id <> :id
                          AND deleted_at IS NULL
                    )
                    """,
            nativeQuery = true)
    boolean existsByPendingEmailAndIdNotInIdentityScope(
            @Param("pendingEmail") String pendingEmail,
            @Param("id") UUID id,
            @Param("identityTenantId") UUID identityTenantId);

    /**
     * Finds a user by their email.
     *
     * @param email the email of the user to find
     * @return an Optional containing the UserEntity if found, or empty if not found
     */
    @Query("""
            SELECT u FROM UserEntity u
            WHERE u.email = :email AND u.identityTenantId IS NULL
            """)
    Optional<UserEntity> findGlobalByEmail(@Param("email") String email);

    @Query(
            value = """
                    SELECT user_record.*
                    FROM javara_users user_record
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = user_record.id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    WHERE user_record.id = :userId
                      AND user_record.deleted_at IS NULL
                      AND membership.tenant_id = :tenantId
                      AND membership.status = 'ACTIVE'
                      AND tenant.status = 'ACTIVE'
                    FOR UPDATE OF user_record
                    """,
            nativeQuery = true)
    Optional<UserEntity> findMemberByIdForUpdate(
            @Param("userId") UUID userId,
            @Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT user_record.*
                    FROM javara_users user_record
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = user_record.id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    WHERE user_record.id = :userId
                      AND user_record.deleted_at IS NULL
                      AND membership.tenant_id = :tenantId
                      AND membership.status = 'ACTIVE'
                      AND tenant.status = 'ACTIVE'
                    """,
            nativeQuery = true)
    Optional<UserEntity> findMemberById(
            @Param("userId") UUID userId,
            @Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM javara_tenant_memberships membership
                        JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                        JOIN javara_users user_record ON user_record.id = membership.user_id
                        WHERE membership.user_id = :userId
                          AND membership.tenant_id = :tenantId
                          AND membership.status = 'ACTIVE'
                          AND tenant.status = 'ACTIVE'
                          AND user_record.is_active = TRUE
                          AND user_record.deleted_at IS NULL
                    )
                    """,
            nativeQuery = true)
    boolean hasActiveMembership(
            @Param("userId") UUID userId,
            @Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT user_record.id AS id,
                           user_record.email AS email,
                           user_record.is_active AS "isActive",
                           user_record.created_at AS "createdAt",
                           user_record.updated_at AS "updatedAt",
                           user_record.deleted_at AS "deletedAt"
                    FROM javara_users user_record
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = user_record.id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    WHERE user_record.id = :userId
                      AND user_record.deleted_at IS NULL
                      AND membership.tenant_id = :tenantId
                      AND membership.status = 'ACTIVE'
                      AND tenant.status = 'ACTIVE'
                    """,
            nativeQuery = true)
    Optional<UserSelectColumn> findMemberByIdWithSelectedColumns(
            @Param("userId") UUID userId,
            @Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT user_record.id AS id,
                           user_record.email AS email,
                           user_record.is_active AS "isActive",
                           user_record.created_at AS "createdAt",
                           user_record.updated_at AS "updatedAt",
                           user_record.deleted_at AS "deletedAt"
                    FROM javara_users user_record
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = user_record.id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    WHERE user_record.deleted_at IS NULL
                      AND membership.tenant_id = :tenantId
                      AND membership.status = 'ACTIVE'
                      AND tenant.status = 'ACTIVE'
                    ORDER BY user_record.created_at DESC, user_record.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(*)
                    FROM javara_users user_record
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = user_record.id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    WHERE user_record.deleted_at IS NULL
                      AND membership.tenant_id = :tenantId
                      AND membership.status = 'ACTIVE'
                      AND tenant.status = 'ACTIVE'
                    """,
            nativeQuery = true)
    Page<UserSelectColumn> findAllTenantUsersPage(
            @Param("tenantId") UUID tenantId,
            Pageable pageable);

    @Query(
            value = """
                    SELECT EXISTS (
                        SELECT 1
                        FROM javara_user_role_assignments assignment
                        JOIN javara_tenant_memberships membership
                          ON membership.user_id = assignment.user_id
                         AND membership.tenant_id = assignment.tenant_id
                        JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                        JOIN javara_user_role_details detail ON detail.role_id = assignment.role_id
                        JOIN javara_user_roles role ON role.id = assignment.role_id
                        JOIN javara_users user_record ON user_record.id = assignment.user_id
                        WHERE assignment.user_id = :userId
                          AND tenant.id = :tenantId
                          AND tenant.status = 'ACTIVE'
                          AND membership.status = 'ACTIVE'
                          AND role.active = TRUE
                          AND user_record.is_active = TRUE
                          AND user_record.deleted_at IS NULL
                          AND detail.permission_key = :permission
                    )
                    """,
            nativeQuery = true)
    boolean hasPermission(
            @Param("userId") UUID userId,
            @Param("permission") String permission,
            @Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT id
                    FROM javara_tenants
                    WHERE id = :tenantId AND status = 'ACTIVE'
                    FOR UPDATE
                    """,
            nativeQuery = true)
    UUID lockTenantForUpdate(@Param("tenantId") UUID tenantId);

    @Query(
            value = """
                    SELECT COUNT(DISTINCT assignment.user_id)
                    FROM javara_user_role_assignments assignment
                    JOIN javara_tenant_memberships membership
                      ON membership.user_id = assignment.user_id
                     AND membership.tenant_id = assignment.tenant_id
                    JOIN javara_tenants tenant ON tenant.id = membership.tenant_id
                    JOIN javara_user_role_details detail ON detail.role_id = assignment.role_id
                    JOIN javara_user_roles role ON role.id = assignment.role_id
                    JOIN javara_users user_record ON user_record.id = assignment.user_id
                    WHERE tenant.id = :tenantId
                      AND tenant.status = 'ACTIVE'
                      AND membership.status = 'ACTIVE'
                      AND role.active = TRUE
                      AND user_record.is_active = TRUE
                      AND user_record.deleted_at IS NULL
                      AND detail.permission_key = 'roles:assign'
                    """,
            nativeQuery = true)
    long countActiveRoleManagers(@Param("tenantId") UUID tenantId);
    
    /**
     * Finds a user by their ID with selected columns.
     *
     * @param id the ID of the user to find
     * @return an Optional containing the UserSelectColumn projection if found, or empty if not found
     */
    @Query("SELECT u.id AS id, u.email AS email, " +
           "u.isActive AS isActive, u.createdAt AS createdAt, " +
           "u.updatedAt AS updatedAt, u.deletedAt AS deletedAt " +
           "FROM UserEntity u WHERE u.id = :id")
    Optional<UserSelectColumn> findUserByIdWithSelectedColumns(@Param("id") UUID id);

    @Query(
            value = "SELECT u.id AS id, u.email AS email, "
                    + "u.isActive AS isActive, u.createdAt AS createdAt, "
                    + "u.updatedAt AS updatedAt, u.deletedAt AS deletedAt "
                    + "FROM UserEntity u",
            countQuery = "SELECT COUNT(u) FROM UserEntity u")
    Page<UserSelectColumn> findAllUsersPage(Pageable pageable);
}
