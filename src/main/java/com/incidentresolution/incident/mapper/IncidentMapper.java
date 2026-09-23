package com.incidentresolution.incident.mapper;

import com.incidentresolution.incident.dto.IncidentResponse;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.repository.*;
import com.incidentresolution.alert.repository.AlertRepository;
import com.incidentresolution.alert.mapper.AlertMapper;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class IncidentMapper {
    private final ManagedServiceRepository services; private final IncidentAlertRepository links;
    private final AlertRepository alerts; private final AlertMapper alertMapper; private final IncidentTimelineRepository timeline;
    public IncidentMapper(ManagedServiceRepository services, IncidentAlertRepository links, AlertRepository alerts,
                          AlertMapper alertMapper, IncidentTimelineRepository timeline) {
        this.services=services; this.links=links; this.alerts=alerts; this.alertMapper=alertMapper; this.timeline=timeline;
    }
    public IncidentResponse toResponse(Incident incident) {
        var service=incident.getAffectedServiceId()==null ? null : services.findById(incident.getAffectedServiceId())
            .map(s -> new IncidentResponse.ServiceRef(s.getId(),s.getName())).orElse(null);
        var linked=links.findByIncidentIdOrderByAddedAtAsc(incident.getId());
        var alertResponses=alerts.findAllById(linked.stream().map(l -> l.getAlertId()).toList()).stream()
            .sorted(Comparator.comparing(a -> a.getDetectedAt())).map(alertMapper::toResponse).toList();
        var entries=timeline.findByIncidentIdOrderByCreatedAtAscIdAsc(incident.getId()).stream()
            .map(e -> new IncidentResponse.TimelineEntry(e.getId(),e.getEntryType(),e.getPreviousState(),e.getNewState(),e.getCreatedAt(),e.getPayload())).toList();
        return new IncidentResponse(incident.getId(),incident.getIncidentNumber(),incident.getTitle(),incident.getDescription(),
            incident.getSeverity(),incident.getStatus(),service,incident.getEnvironment(),incident.getDetectedAt(),incident.getResolvedAt(),
            incident.getAssignedUserId(),incident.getAssignedTeam(),incident.getCorrelationKey(),alertResponses,entries,incident.getSource());
    }
}
