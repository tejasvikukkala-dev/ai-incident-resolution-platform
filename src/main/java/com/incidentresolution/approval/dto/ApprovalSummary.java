package com.incidentresolution.approval.dto;

import java.util.UUID;
import java.time.OffsetDateTime;
import com.incidentresolution.approval.entity.ApprovalRequest;

public record ApprovalSummary(UUID id, UUID remediationPlanId, UUID incidentId, ApprovalRequest.Status status) {}
