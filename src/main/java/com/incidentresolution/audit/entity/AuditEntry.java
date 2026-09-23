package com.incidentresolution.audit.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_entries")
@org.hibernate.annotations.Immutable
public class AuditEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    public UUID getActorUserId() { return actorUserId; }
    public void setActorUserId(UUID actorUserId) { this.actorUserId = actorUserId; }

    @Column(name = "actor_service", length = 200)
    private String actorService;

    public String getActorService() { return actorService; }
    public void setActorService(String actorService) { this.actorService = actorService; }

    @Column(name = "action", nullable = false, length = 200)
    private String action;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    @Column(name = "entity_type", length = 200)
    private String entityType;

    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }

    @Column(name = "entity_id")
    private UUID entityId;

    public UUID getEntityId() { return entityId; }
    public void setEntityId(UUID entityId) { this.entityId = entityId; }

    @Column(name = "timestamp", nullable = false)
    private OffsetDateTime timestamp = OffsetDateTime.now();

    public OffsetDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(OffsetDateTime timestamp) { this.timestamp = timestamp; }

    @Column(name = "correlation_id")
    private UUID correlationId;

    public UUID getCorrelationId() { return correlationId; }
    public void setCorrelationId(UUID correlationId) { this.correlationId = correlationId; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "previous_state", columnDefinition = "jsonb")
    private JsonNode previousState;

    public JsonNode getPreviousState() { return previousState; }
    public void setPreviousState(JsonNode previousState) { this.previousState = previousState; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_state", columnDefinition = "jsonb")
    private JsonNode newState;

    public JsonNode getNewState() { return newState; }
    public void setNewState(JsonNode newState) { this.newState = newState; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private JsonNode metadata;

    public JsonNode getMetadata() { return metadata; }
    public void setMetadata(JsonNode metadata) { this.metadata = metadata; }

}
