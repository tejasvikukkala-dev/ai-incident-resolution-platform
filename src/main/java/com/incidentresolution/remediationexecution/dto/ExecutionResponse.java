package com.incidentresolution.remediationexecution.dto;

import com.incidentresolution.remediationexecution.entity.ExecutionRecord;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import java.time.OffsetDateTime;

public record ExecutionResponse(UUID id,UUID incidentId,UUID remediationPlanId,ExecutionRecord.Status status,
    String executorType,OffsetDateTime startedAt,OffsetDateTime completedAt,ExecutionRecord.VerificationStatus verificationStatus,
    OffsetDateTime verifiedAt,JsonNode logs,JsonNode verificationDetails) {}
