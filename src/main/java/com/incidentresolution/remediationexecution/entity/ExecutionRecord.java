package com.incidentresolution.remediationexecution.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "execution_records")
public class ExecutionRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "remediation_plan_id")
    private UUID remediationPlanId;

    public UUID getRemediationPlanId() { return remediationPlanId; }
    public void setRemediationPlanId(UUID remediationPlanId) { this.remediationPlanId = remediationPlanId; }

    @Column(name = "incident_id")
    private UUID incidentId;

    public UUID getIncidentId() { return incidentId; }
    public void setIncidentId(UUID incidentId) { this.incidentId = incidentId; }

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt = OffsetDateTime.now();

    public OffsetDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(OffsetDateTime startedAt) { this.startedAt = startedAt; }

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    public OffsetDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(OffsetDateTime completedAt) { this.completedAt = completedAt; }

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private Status status = Status.RUNNING;

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "logs", columnDefinition = "jsonb")
    private JsonNode logs;

    public JsonNode getLogs() { return logs; }
    public void setLogs(JsonNode logs) { this.logs = logs; }

    @Column(name = "executor_type", length = 100)
    private String executorType;

    public String getExecutorType() { return executorType; }
    public void setExecutorType(String executorType) { this.executorType = executorType; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "executor_metadata", columnDefinition = "jsonb")
    private JsonNode executorMetadata;

    public JsonNode getExecutorMetadata() { return executorMetadata; }
    public void setExecutorMetadata(JsonNode executorMetadata) { this.executorMetadata = executorMetadata; }

    @Column(name = "rollback_performed", nullable = false)
    private Boolean rollbackPerformed = false;

    public Boolean getRollbackPerformed() { return rollbackPerformed; }
    public void setRollbackPerformed(Boolean rollbackPerformed) { this.rollbackPerformed = rollbackPerformed; }

    @Column(name = "created_by")
    private UUID createdBy;

    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 50)
    private VerificationStatus verificationStatus = VerificationStatus.NOT_STARTED;

    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(VerificationStatus verificationStatus) { this.verificationStatus = verificationStatus; }

    @Column(name = "verified_at")
    private OffsetDateTime verifiedAt;

    public OffsetDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(OffsetDateTime verifiedAt) { this.verifiedAt = verifiedAt; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "verification_details", columnDefinition = "jsonb")
    private JsonNode verificationDetails;

    public JsonNode getVerificationDetails() { return verificationDetails; }
    public void setVerificationDetails(JsonNode verificationDetails) { this.verificationDetails = verificationDetails; }

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public enum Status { RUNNING, SUCCEEDED, FAILED, ROLLED_BACK }
    public enum VerificationStatus { NOT_STARTED, PENDING, VERIFYING, PASSED, FAILED }
}
