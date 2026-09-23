package com.incidentresolution.incident.dto;

import com.incidentresolution.incident.entity.Incident;
import jakarta.validation.constraints.*;
import java.util.UUID;

public final class IncidentRequests {
    private IncidentRequests() {}
    public record StatusChange(@NotNull Incident.Status status) {}
    /** Null values clear the corresponding assignment. */
    public record Assignment(UUID userId, @Size(max=200) String team) {}
}
