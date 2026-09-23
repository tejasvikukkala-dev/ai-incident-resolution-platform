package com.incidentresolution.incident.dto;

import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.alert.dto.AlertResponse;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record IncidentResponse(UUID id, String incidentNumber, String title, String description,
    Incident.Severity severity, Incident.Status status, ServiceRef service, String environment,
    OffsetDateTime detectedAt, OffsetDateTime resolvedAt, UUID assignedUserId, String assignedTeam,
    String correlationKey, List<AlertResponse> alerts, List<TimelineEntry> timeline, String source) {
    public record ServiceRef(UUID id, String name) {}
    public record TimelineEntry(UUID id, String entryType, String previousState, String newState,
                                OffsetDateTime createdAt, JsonNode payload) {}
}
