package com.elsyah.tech.javara.core.entity.authentication;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

@Entity
@Table(name = "javara_auth_sessions",
		indexes = @Index(name = "idx_auth_sessions_account",
				columnList = "account_id, authenticated_at DESC"))
public class AuthSessionEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "session_id", nullable = false, updatable = false)
	private UUID sessionId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "account_id", nullable = false)
	private UserAccountEntity account;

	@CreationTimestamp
	@Column(name = "authenticated_at", nullable = false, updatable = false)
	private Instant authenticatedAt;

	@CreationTimestamp
	@Column(name = "last_activity_at", nullable = false)
	private Instant lastActivityAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "authentication_context", nullable = false, columnDefinition = "text")
	private String authenticationContext;

	protected AuthSessionEntity() {
	}

	public AuthSessionEntity(UserAccountEntity account, Instant expiresAt, String authenticationContext) {
		this.account = account;
		this.expiresAt = expiresAt;
		this.authenticationContext = authenticationContext;
	}

	public UUID getSessionId() {
		return sessionId;
	}

	public UserAccountEntity getAccount() {
		return account;
	}

	public Instant getAuthenticatedAt() {
		return authenticatedAt;
	}

	public Instant getLastActivityAt() {
		return lastActivityAt;
	}

	public void setLastActivityAt(Instant lastActivityAt) {
		this.lastActivityAt = lastActivityAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Instant expiresAt) {
		this.expiresAt = expiresAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

	public void setRevokedAt(Instant revokedAt) {
		this.revokedAt = revokedAt;
	}

	public String getAuthenticationContext() {
		return authenticationContext;
	}

	public void setAuthenticationContext(String authenticationContext) {
		this.authenticationContext = authenticationContext;
	}
}
