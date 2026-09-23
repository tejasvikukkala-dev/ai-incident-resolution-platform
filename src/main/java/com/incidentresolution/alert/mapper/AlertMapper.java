package com.incidentresolution.alert.mapper;

import com.incidentresolution.alert.entity.Alert;
import com.incidentresolution.alert.dto.AlertSummary;
import org.springframework.stereotype.Component;

@Component
public class AlertMapper {
    public AlertSummary toSummary(Alert entity) {
        return entity == null ? null : new AlertSummary(entity.getId(), entity.getSource(), entity.getExternalId(), entity.getSeverity(), entity.getDetectedAt());
    }
    public com.incidentresolution.alert.dto.AlertResponse toResponse(Alert entity) {
        return new com.incidentresolution.alert.dto.AlertResponse(entity.getId(), entity.getSource(),
            entity.getExternalId(), entity.getServiceId(), entity.getEnvironment(), entity.getSeverity(),
            entity.getMessage(), entity.getDetectedAt(), entity.getDedupKey(), entity.getCreatedAt(),
            entity.getHost(), entity.getPod(), entity.getMetricName(), entity.getMetricValue());
    }
}
