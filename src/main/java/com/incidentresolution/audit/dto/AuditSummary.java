package com.incidentresolution.audit.dto;

import java.util.UUID;
import java.time.OffsetDateTime;
import com.incidentresolution.audit.entity.AuditEntry;

public record AuditSummary(UUID id, String action, String entityType, UUID entityId, OffsetDateTime timestamp) {}
