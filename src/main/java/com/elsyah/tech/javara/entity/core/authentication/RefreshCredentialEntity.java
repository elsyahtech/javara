package com.elsyah.tech.javara.entity.core.authentication;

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

@Entity
@Table(name = "javara_refresh_credentials",
		indexes = @Index(name = "idx_refresh_credentials_session", columnList = "session_id"))
public class RefreshCredentialEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "credential_id", nullable = false, updatable = false)
	private UUID credentialId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", nullable = false)
	private AuthSessionEntity session;

	@Column(name = "token_hash", nullable = false, unique = true, length = 255)
	private String tokenHash;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	protected RefreshCredentialEntity() {
	}

	public RefreshCredentialEntity(AuthSessionEntity session, String tokenHash, Instant expiresAt) {
		this.session = session;
		this.tokenHash = tokenHash;
		this.expiresAt = expiresAt;
	}

	public UUID getCredentialId() {
		return credentialId;
	}

	public AuthSessionEntity getSession() {
		return session;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public void setTokenHash(String tokenHash) {
		this.tokenHash = tokenHash;
	}

	public Instant getCreatedAt() {
		return createdAt;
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
}
