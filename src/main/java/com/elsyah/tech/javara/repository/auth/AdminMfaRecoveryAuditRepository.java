package com.elsyah.tech.javara.repository.auth;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.auth.AdminMfaRecoveryAuditEntity;

public interface AdminMfaRecoveryAuditRepository
        extends JpaRepository<AdminMfaRecoveryAuditEntity, UUID> {}
