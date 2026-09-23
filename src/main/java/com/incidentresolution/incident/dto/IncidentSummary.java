package com.incidentresolution.incident.dto;

import java.util.UUID;
import java.time.OffsetDateTime;
import com.incidentresolution.incident.entity.Incident;

public record IncidentSummary(UUID id, String incidentNumber, String title, Incident.Severity severity, Incident.Status status) {}
