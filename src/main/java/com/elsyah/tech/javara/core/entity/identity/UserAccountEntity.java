package com.elsyah.tech.javara.core.entity.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.elsyah.tech.javara.core.entity.tenancy.TenantEntity;

@Entity
@Table(name = "javara_user_accounts")
public class UserAccountEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "account_id", nullable = false, updatable = false)
	private UUID accountId;

	@Column(name = "email", nullable = false, length = 320)
	private String email;

	@Column(name = "password_hash", length = 255)
	private String passwordHash;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "identity_tenant_id")
	private TenantEntity identityTenant;

	@Enumerated(EnumType.STRING)
	@Column(name = "authentication_source", nullable = false, length = 16)
	private AuthenticationSource authenticationSource;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private Status status = Status.ACTIVE;

	@Column(name = "preferred_time_zone", length = 64)
	private String preferredTimeZone;

	@CreationTimestamp
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "deleted_at")
	private Instant deletedAt;

	protected UserAccountEntity() {
	}

	public UserAccountEntity(String email, String passwordHash, TenantEntity identityTenant,
			AuthenticationSource authenticationSource) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.identityTenant = identityTenant;
		this.authenticationSource = authenticationSource;
	}

	public UUID getAccountId() {
		return accountId;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public TenantEntity getIdentityTenant() {
		return identityTenant;
	}

	public void setIdentityTenant(TenantEntity identityTenant) {
		this.identityTenant = identityTenant;
	}

	public AuthenticationSource getAuthenticationSource() {
		return authenticationSource;
	}

	public void setAuthenticationSource(AuthenticationSource authenticationSource) {
		this.authenticationSource = authenticationSource;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public String getPreferredTimeZone() {
		return preferredTimeZone;
	}

	public void setPreferredTimeZone(String preferredTimeZone) {
		this.preferredTimeZone = preferredTimeZone;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(Instant deletedAt) {
		this.deletedAt = deletedAt;
	}

	public enum AuthenticationSource {
		LOCAL,
		EXTERNAL
	}

	public enum Status {
		ACTIVE,
		SUSPENDED,
		DISABLED
	}
}
