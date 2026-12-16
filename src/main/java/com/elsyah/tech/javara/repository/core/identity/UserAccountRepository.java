package com.elsyah.tech.javara.repository.core.identity;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.elsyah.tech.javara.entity.core.identity.UserAccountEntity;

public interface UserAccountRepository extends JpaRepository<UserAccountEntity, UUID> {
}
