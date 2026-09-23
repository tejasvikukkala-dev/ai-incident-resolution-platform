package com.incidentresolution.audit.dto;

import java.time.OffsetDateTime;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;

public record AuditResponse(UUID id,UUID actorUserId,String actor,String action,String entityType,UUID entityId,
    OffsetDateTime timestamp,UUID correlationId,JsonNode previousState,JsonNode newState,JsonNode metadata) {}
