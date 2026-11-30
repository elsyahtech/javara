package com.elsyah.tech.javara.repository.auth;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.entity.auth.AdminPasswordResetAuditEntity;

/**
 * Repository for managing admin password reset audit entities.
 * 
 * @author: Elmansyah
 * @version: 1.0.0
 * @since: 2026-11-30
 * @contact: https://www.linkedin.com/in/elmansyah
 */
public interface AdminPasswordResetAuditRepository
        extends JpaRepository<AdminPasswordResetAuditEntity, UUID> {
    @Modifying
    @Transactional
    void deleteByActorUserId(UUID actorUserId);

    @Modifying
    @Transactional
    void deleteByTargetUserId(UUID targetUserId);
}
