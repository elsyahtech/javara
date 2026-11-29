package com.elsyah.tech.javara.service.user;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.elsyah.tech.javara.response.user.RoleAuditEventResponse;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class RoleAuditService {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public RoleAuditService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            EventType eventType,
            UUID actorUserId,
            UUID targetUserId,
            String roleKey,
            Object beforeState,
            Object afterState) {
        jdbcTemplate.update(
                """
                INSERT INTO javara_role_audit_events (
                    event_type,
                    actor_type,
                    actor_user_id,
                    target_user_id,
                    role_key,
                    before_state,
                    after_state
                )
                VALUES (?, ?, ?, ?, ?, CAST(? AS JSONB), CAST(? AS JSONB))
                """,
                eventType.name(),
                actorUserId == null ? "SYSTEM" : "USER",
                actorUserId,
                targetUserId,
                roleKey,
                serialize(beforeState),
                serialize(afterState));
    }

    @Transactional(readOnly = true)
    public AuditPage findEvents(int page, int size) {
        long offset = (long) page * size;
        Long totalRows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM javara_role_audit_events",
                Long.class);
        long totalElements = totalRows == null ? 0L : totalRows;
        List<RoleAuditEventResponse> events = jdbcTemplate.query(
                """
                SELECT id,
                       event_type,
                       actor_type,
                       actor_user_id,
                       target_user_id,
                       role_key,
                       before_state::text AS before_state,
                       after_state::text AS after_state,
                       occurred_at
                FROM javara_role_audit_events
                ORDER BY occurred_at DESC, id DESC
                LIMIT ? OFFSET ?
                """,
                (result, rowNumber) -> new RoleAuditEventResponse(
                        result.getObject("id", UUID.class),
                        result.getString("event_type"),
                        result.getString("actor_type"),
                        result.getObject("actor_user_id", UUID.class),
                        result.getObject("target_user_id", UUID.class),
                        result.getString("role_key"),
                        readState(result.getString("before_state")),
                        readState(result.getString("after_state")),
                        result.getTimestamp("occurred_at").toInstant()),
                size,
                offset);
        return new AuditPage(
                events,
                page,
                size,
                totalElements,
                totalElements == 0 ? 0L : ((totalElements - 1) / size) + 1);
    }

    private String serialize(Object state) {
        if (state == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(state);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Role audit state could not be serialized", exception);
        }
    }

    private JsonNode readState(String state) {
        if (state == null) {
            return null;
        }
        try {
            return objectMapper.readTree(state);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Stored role audit state is invalid", exception);
        }
    }

    public record AuditPage(
            List<RoleAuditEventResponse> events,
            int page,
            int size,
            long totalElements,
            long totalPages) {
        public AuditPage {
            events = List.copyOf(events);
        }

        public boolean hasNext() {
            return page + 1L < totalPages;
        }

        public boolean hasPrevious() {
            return page > 0;
        }
    }

    public enum EventType {
        ROLE_CREATED,
        ROLE_UPDATED,
        ROLE_DELETED,
        USER_ROLE_ASSIGNMENT_INITIALIZED,
        USER_ROLE_ASSIGNMENT_REPLACED
    }
}
