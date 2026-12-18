package com.elsyah.tech.javara.core.repository.authentication;

import java.util.UUID;
import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.elsyah.tech.javara.core.entity.authentication.AuthSessionEntity;
import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

public interface AuthSessionRepository extends JpaRepository<AuthSessionEntity, UUID> {
	@Query("""
			select count(session) > 0
			from AuthSessionEntity session
			where session.sessionId = :sessionId
			  and session.account.accountId = :accountId
			  and session.account.status = :accountStatus
			  and session.account.deletedAt is null
			  and session.revokedAt is null
			  and session.expiresAt > :now
			""")
	boolean existsActiveSession(
			@Param("sessionId") UUID sessionId,
			@Param("accountId") UUID accountId,
			@Param("accountStatus") UserAccountEntity.Status accountStatus,
			@Param("now") Instant now);
}
