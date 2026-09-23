package com.incidentresolution.incident.service;

import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.repository.IncidentRepository;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
@Transactional(propagation=Propagation.MANDATORY)
public class IncidentWorkflow {
    private final IncidentRepository incidents; private final HistoryService history; private final EventPublisher events;
    public IncidentWorkflow(IncidentRepository incidents,HistoryService history,EventPublisher events) {
        this.incidents=incidents;this.history=history;this.events=events;
    }
    public Incident lock(UUID id) { return incidents.lockById(id).orElseThrow(() -> DomainException.notFound("Incident")); }
    public void transition(Incident incident,Incident.Status to,Actor actor,String reason) {
        var from=incident.getStatus(); IncidentTransitions.validate(from,to);
        incident.setStatus(to);
        if (to==Incident.Status.RESOLVED) incident.setResolvedAt(OffsetDateTime.now());
        incidents.save(incident);
        history.timeline(incident.getId(),actor,"status.changed",from.name(),to.name(),incident.getId(),Map.of("reason",reason));
        history.audit(actor,"incident.status.changed","incident",incident.getId(),incident.getId(),Map.of("status",from),Map.of("status",to),Map.of("reason",reason));
        events.publish(incident.getId(),incident.getId(),new Events.IncidentUpdated(incident.getId(),to,reason));
    }
}
