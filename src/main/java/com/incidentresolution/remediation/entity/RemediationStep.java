package com.incidentresolution.remediation.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "remediation_steps")
public class RemediationStep {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    @Column(name = "remediation_plan_id", nullable = false)
    private UUID remediationPlanId;

    public UUID getRemediationPlanId() { return remediationPlanId; }
    public void setRemediationPlanId(UUID remediationPlanId) { this.remediationPlanId = remediationPlanId; }

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    public Integer getStepOrder() { return stepOrder; }
    public void setStepOrder(Integer stepOrder) { this.stepOrder = stepOrder; }

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 100)
    private ActionType actionType;

    public ActionType getActionType() { return actionType; }
    public void setActionType(ActionType actionType) { this.actionType = actionType; }

    @Column(name = "target", columnDefinition = "text")
    private String target;

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parameters", columnDefinition = "jsonb")
    private JsonNode parameters;

    public JsonNode getParameters() { return parameters; }
    public void setParameters(JsonNode parameters) { this.parameters = parameters; }

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "rollback_parameters", columnDefinition = "jsonb")
    private JsonNode rollbackParameters;

    public JsonNode getRollbackParameters() { return rollbackParameters; }
    public void setRollbackParameters(JsonNode rollbackParameters) { this.rollbackParameters = rollbackParameters; }

    @Column(name = "timeout_seconds")
    private Integer timeoutSeconds;

    public Integer getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(Integer timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public enum ActionType { RESTART_POD, SCALE_DEPLOYMENT, ROLLBACK_DEPLOYMENT, RESTART_SERVICE, CLEAR_CACHE, RESTART_CONSUMER, NO_ACTION }
}
