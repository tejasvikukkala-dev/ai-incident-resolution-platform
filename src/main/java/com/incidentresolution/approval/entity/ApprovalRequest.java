package com.incidentresolution.approval.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "approval_requests")
public class ApprovalRequest {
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

    @Column(name = "requested_by")
    private UUID requestedBy;

    public UUID getRequestedBy() { return requestedBy; }
    public void setRequestedBy(UUID requestedBy) { this.requestedBy = requestedBy; }

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private Status status = Status.PENDING;

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    @Column(name = "approver_user_id")
    private UUID approverUserId;

    public UUID getApproverUserId() { return approverUserId; }
    public void setApproverUserId(UUID approverUserId) { this.approverUserId = approverUserId; }

    @Column(name = "comments", columnDefinition = "text")
    private String comments;

    public String getComments() { return comments; }
    public void setComments(String comments) { this.comments = comments; }

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt = OffsetDateTime.now();

    public OffsetDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(OffsetDateTime requestedAt) { this.requestedAt = requestedAt; }

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    public OffsetDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(OffsetDateTime resolvedAt) { this.resolvedAt = resolvedAt; }

    @Column(name = "correlation_id")
    private UUID correlationId;

    public UUID getCorrelationId() { return correlationId; }
    public void setCorrelationId(UUID correlationId) { this.correlationId = correlationId; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "workflow_snapshot", columnDefinition = "jsonb")
    private JsonNode workflowSnapshot;

    public JsonNode getWorkflowSnapshot() { return workflowSnapshot; }
    public void setWorkflowSnapshot(JsonNode workflowSnapshot) { this.workflowSnapshot = workflowSnapshot; }

    public enum Status { PENDING, APPROVED, REJECTED, TIMED_OUT }
}
