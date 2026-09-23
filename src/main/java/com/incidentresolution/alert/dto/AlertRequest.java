package com.incidentresolution.alert.dto;

import com.incidentresolution.alert.entity.Alert;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.math.BigDecimal;

public record AlertRequest(
    @NotBlank @Size(max=100) String source,
    @Size(max=500) String externalId,
    @NotBlank @Size(max=200) String service,
    @NotBlank @Size(max=100) String environment,
    @NotNull Alert.Severity severity,
    @NotBlank @Size(max=4000) String message,
    @NotNull @PastOrPresent OffsetDateTime detectedAt,
    @Size(max=200) String errorFamily,
    @Size(max=200) String correlationKey,
    @Size(max=255) String host,
    @Size(max=255) String pod,
    @Size(max=255) String cluster,
    @Size(max=255) String metricName,
    BigDecimal metricValue,
    JsonNode rawPayload) {}
