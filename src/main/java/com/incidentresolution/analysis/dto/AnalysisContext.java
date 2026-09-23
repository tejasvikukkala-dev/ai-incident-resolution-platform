package com.incidentresolution.analysis.dto;

import com.incidentresolution.incident.dto.IncidentResponse;
import java.time.OffsetDateTime;

/** Immutable snapshot for a future AIProvider; includes linked alerts and timeline. */
public record AnalysisContext(int schemaVersion, OffsetDateTime capturedAt, IncidentResponse incident) {}
