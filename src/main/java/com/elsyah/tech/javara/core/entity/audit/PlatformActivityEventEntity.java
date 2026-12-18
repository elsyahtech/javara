package com.elsyah.tech.javara.core.entity.audit;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.elsyah.tech.javara.core.entity.identity.UserAccountEntity;

import tools.jackson.databind.JsonNode;

@Entity
@Table(name = "javara_platform_activity_events",
		indexes = {
				@Index(name = "idx_platform_activity_events_occurred",
						columnList = "occurred_at DESC, event_id DESC"),
				@Index(name = "idx_platform_activity_events_actor",
						columnList = "actor_account_id, occurred_at DESC")
		})
public class PlatformActivityEventEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "event_id", nullable = false, updatable = false)
	private UUID eventId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "actor_account_id", nullable = false)
	private UserAccountEntity actor;

	@Column(name = "action", nullable = false, length = 160)
	private String action;

	@Column(name = "target_type", nullable = false, length = 160)
	private String targetType;

	@Column(name = "target_id", nullable = false, length = 255)
	private String targetId;

	@CreationTimestamp
	@Column(name = "occurred_at", nullable = false, updatable = false)
	private Instant occurredAt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "metadata", columnDefinition = "jsonb")
	private JsonNode metadata;

	protected PlatformActivityEventEntity() {
	}

	public PlatformActivityEventEntity(UserAccountEntity actor, String action, String targetType, String targetId,
			JsonNode metadata) {
		this.actor = actor;
		this.action = action;
		this.targetType = targetType;
		this.targetId = targetId;
		this.metadata = metadata;
	}

	public UUID getEventId() {
		return eventId;
	}

	public UserAccountEntity getActor() {
		return actor;
	}

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
	}

	public String getTargetType() {
		return targetType;
	}

	public void setTargetType(String targetType) {
		this.targetType = targetType;
	}

	public String getTargetId() {
		return targetId;
	}

	public void setTargetId(String targetId) {
		this.targetId = targetId;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public JsonNode getMetadata() {
		return metadata;
	}

	public void setMetadata(JsonNode metadata) {
		this.metadata = metadata;
	}
}
