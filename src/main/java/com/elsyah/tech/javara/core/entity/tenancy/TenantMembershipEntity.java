package com.elsyah.tech.javara.core.entity.tenancy;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

@Entity
@Table(name = "javara_tenant_memberships", indexes = {
		@Index(name = "idx_tenant_memberships_tenant_status", columnList = "tenant_id, status")
})
public class TenantMembershipEntity {

	@EmbeddedId
	private Id id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId("accountId")
	@JoinColumn(name = "account_id", nullable = false)
	private UserAccountEntity account;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId("tenantId")
	@JoinColumn(name = "tenant_id", nullable = false)
	private TenantEntity tenant;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private Status status = Status.ACTIVE;

	@CreationTimestamp
	@Column(name = "joined_at", nullable = false, updatable = false)
	private Instant joinedAt;

	@UpdateTimestamp
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected TenantMembershipEntity() {
	}

	public TenantMembershipEntity(UserAccountEntity account, TenantEntity tenant) {
		this.account = account;
		this.tenant = tenant;
		this.id = new Id(account.getAccountId(), tenant.getTenantId());
	}

	public Id getId() {
		return id;
	}

	public UserAccountEntity getAccount() {
		return account;
	}

	public TenantEntity getTenant() {
		return tenant;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

	public void setJoinedAt(Instant joinedAt) {
		this.joinedAt = joinedAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum Status {
		ACTIVE,
		SUSPENDED
	}

	@Embeddable
	public static class Id implements Serializable {

		private static final long serialVersionUID = 1L;

		@Column(name = "account_id", nullable = false)
		private UUID accountId;

		@Column(name = "tenant_id", nullable = false)
		private UUID tenantId;

		public Id() {
		}

		public Id(UUID accountId, UUID tenantId) {
			this.accountId = accountId;
			this.tenantId = tenantId;
		}

		public UUID getAccountId() {
			return accountId;
		}

		public UUID getTenantId() {
			return tenantId;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof Id that)) {
				return false;
			}
			return Objects.equals(accountId, that.accountId) && Objects.equals(tenantId, that.tenantId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(accountId, tenantId);
		}
	}
}
