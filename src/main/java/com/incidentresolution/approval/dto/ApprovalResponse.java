package com.incidentresolution.approval.dto;

import com.incidentresolution.approval.entity.ApprovalRequest;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ApprovalResponse(UUID id,UUID incidentId,UUID remediationPlanId,ApprovalRequest.Status status,
    UUID requestedBy,UUID approverUserId,String comments,OffsetDateTime requestedAt,OffsetDateTime resolvedAt,JsonNode workflowSnapshot) {}
