package com.incidentresolution.incident.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "incidents")
public class Incident {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "incident_number", nullable = false, length = 50)
    private String incidentNumber;

    public String getIncidentNumber() { return incidentNumber; }
    public void setIncidentNumber(String incidentNumber) { this.incidentNumber = incidentNumber; }

    @Column(name = "title", nullable = false, length = 500)
    private String title;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    @Column(name = "description", columnDefinition = "text")
    private String description;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 50)
    private Severity severity;

    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private Status status;

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    @Column(name = "source", length = 100)
    private String source;

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    @Column(name = "environment", length = 100)
    private String environment;

    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }

    @Column(name = "affected_service_id")
    private UUID affectedServiceId;

    public UUID getAffectedServiceId() { return affectedServiceId; }
    public void setAffectedServiceId(UUID affectedServiceId) { this.affectedServiceId = affectedServiceId; }

    @Column(name = "detected_at", nullable = false)
    private OffsetDateTime detectedAt;

    public OffsetDateTime getDetectedAt() { return detectedAt; }
    public void setDetectedAt(OffsetDateTime detectedAt) { this.detectedAt = detectedAt; }

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    public OffsetDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(OffsetDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    public UUID getAssignedUserId() { return assignedUserId; }
    public void setAssignedUserId(UUID assignedUserId) { this.assignedUserId = assignedUserId; }

    @Column(name = "assigned_team", length = 200)
    private String assignedTeam;

    public String getAssignedTeam() { return assignedTeam; }
    public void setAssignedTeam(String assignedTeam) { this.assignedTeam = assignedTeam; }

    @Column(name = "correlation_key", length = 500)
    private String correlationKey;

    public String getCorrelationKey() { return correlationKey; }
    public void setCorrelationKey(String correlationKey) { this.correlationKey = correlationKey; }

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt = OffsetDateTime.now();

    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }

    @Column(name = "created_by")
    private UUID createdBy;

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    @PreUpdate
    void touch() { updatedAt = OffsetDateTime.now(); }

    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Status { OPEN, INVESTIGATING, AI_ANALYZING, ROOT_CAUSE_IDENTIFIED, AWAITING_APPROVAL, REMEDIATING, VERIFYING, RESOLVED, FAILED, CLOSED }
}
