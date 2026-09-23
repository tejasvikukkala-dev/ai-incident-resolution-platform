package com.incidentresolution.alert.dto;

import java.util.UUID;
import java.time.OffsetDateTime;
import com.incidentresolution.alert.entity.Alert;

public record AlertSummary(UUID id, String source, String externalId, Alert.Severity severity, OffsetDateTime detectedAt) {}
