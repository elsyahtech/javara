package com.elsyah.tech.javara.repository.auth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.auth.MfaMethod;
import com.elsyah.tech.javara.entity.auth.UserMfaMethodEntity;

/**
 * Repository for managing user MFA method entities.
 *
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public interface UserMfaMethodRepository extends JpaRepository<UserMfaMethodEntity, UUID> {
    List<UserMfaMethodEntity> findAllByUserIdAndEnabledTrueOrderByCreatedAtAsc(UUID userId);

    Optional<UserMfaMethodEntity> findByUserIdAndMethod(UUID userId, MfaMethod method);

    Optional<UserMfaMethodEntity> findByUserIdAndMethodAndEnabledTrue(
            UUID userId, MfaMethod method);

    void deleteByUserIdAndMethod(UUID userId, MfaMethod method);

    @Transactional
    void deleteByUserId(UUID userId);
}
