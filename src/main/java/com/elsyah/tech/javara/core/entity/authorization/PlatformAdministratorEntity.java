package com.elsyah.tech.javara.core.entity.authorization;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

@Entity
@Table(name = "javara_platform_administrators",
		indexes = @Index(name = "idx_platform_administrators_status", columnList = "status"))
public class PlatformAdministratorEntity {

	@Id
	@Column(name = "account_id", nullable = false, updatable = false)
	private java.util.UUID accountId;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "account_id", nullable = false)
	private UserAccountEntity account;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private Status status = Status.ACTIVE;

	@CreationTimestamp
	@Column(name = "granted_at", nullable = false, updatable = false)
	private Instant grantedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "granted_by")
	private UserAccountEntity grantedBy;

	protected PlatformAdministratorEntity() {
	}

	public PlatformAdministratorEntity(UserAccountEntity account, UserAccountEntity grantedBy) {
		this.account = account;
		this.grantedBy = grantedBy;
	}

	public java.util.UUID getAccountId() {
		return accountId;
	}

	public UserAccountEntity getAccount() {
		return account;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Instant getGrantedAt() {
		return grantedAt;
	}

	public UserAccountEntity getGrantedBy() {
		return grantedBy;
	}

	public void setGrantedBy(UserAccountEntity grantedBy) {
		this.grantedBy = grantedBy;
	}

	public enum Status {
		ACTIVE,
		REVOKED
	}
}
