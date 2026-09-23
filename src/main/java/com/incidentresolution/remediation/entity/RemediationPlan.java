package com.incidentresolution.remediation.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "remediation_plans")
public class RemediationPlan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "incident_id", nullable = false)
    private UUID incidentId;

    public UUID getIncidentId() { return incidentId; }
    public void setIncidentId(UUID incidentId) { this.incidentId = incidentId; }

    @Column(name = "title", nullable = false, length = 500)
    private String title;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    @Column(name = "description", columnDefinition = "text")
    private String description;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private RiskLevel riskLevel = RiskLevel.LOW;

    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }

    @Column(name = "requires_approval", nullable = false)
    private Boolean requiresApproval = false;

    public Boolean getRequiresApproval() { return requiresApproval; }
    public void setRequiresApproval(Boolean requiresApproval) { this.requiresApproval = requiresApproval; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "approval_policy_snapshot", columnDefinition = "jsonb")
    private JsonNode approvalPolicySnapshot;

    public JsonNode getApprovalPolicySnapshot() { return approvalPolicySnapshot; }
    public void setApprovalPolicySnapshot(JsonNode approvalPolicySnapshot) { this.approvalPolicySnapshot = approvalPolicySnapshot; }

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private Status status = Status.PENDING;

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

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

    public enum RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Status { PENDING, EXECUTING, COMPLETED, FAILED }
}
