package com.incidentresolution.alert.dto;

import com.incidentresolution.alert.entity.Alert;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AlertResponse(UUID id, String source, String externalId, UUID serviceId,
                            String environment, Alert.Severity severity, String message,
                            OffsetDateTime detectedAt, String dedupKey, OffsetDateTime createdAt,
                            String host, String pod, String metricName, java.math.BigDecimal metricValue) {}
