package com.incidentresolution.correlation.service;

import com.incidentresolution.alert.entity.Alert;
import com.incidentresolution.alert.repository.AlertRepository;
import com.incidentresolution.alert.service.AlertServiceImpl;
import com.incidentresolution.incident.entity.*;
import com.incidentresolution.incident.repository.*;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.support.DatabaseLocks;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.inbox.EventInbox;
import com.incidentresolution.messaging.event.Events;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CorrelationServiceImpl implements CorrelationService {
    private final AlertRepository alerts;private final IncidentRepository incidents;private final IncidentAlertRepository links;
    private final DatabaseLocks locks;private final EventInbox inbox;private final EventPublisher events;private final HistoryService history;
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entityManager;
    private final Duration window;
    public CorrelationServiceImpl(AlertRepository alerts,IncidentRepository incidents,IncidentAlertRepository links,DatabaseLocks locks,
                                   EventInbox inbox,EventPublisher events,HistoryService history,@Value("${app.correlation.window:PT5M}") Duration window) {
        this.alerts=alerts;this.incidents=incidents;this.links=links;this.locks=locks;this.inbox=inbox;this.events=events;this.history=history;
        if (window.isZero()||window.isNegative()) throw new IllegalArgumentException("Correlation window must be positive");this.window=window;
    }
    @Transactional public void correlate(UUID eventId,UUID alertId) {
        if (!inbox.firstDelivery("correlation-v1",eventId)) return;
        Alert alert=alerts.findById(alertId).orElseThrow(() -> DomainException.notFound("Alert"));
        String family=alert.getRawPayload()==null?"":alert.getRawPayload().path("_ingestion").path("errorFamily").asText("");
        String explicit=alert.getRawPayload()==null?"":alert.getRawPayload().path("_ingestion").path("correlationKey").asText("");
        String key=AlertServiceImpl.hashParts(Objects.toString(alert.getServiceId(),""),alert.getEnvironment(),alert.getSeverity().name(),family,explicit);
        locks.acquire("correlation:"+key);
        if (links.existsByAlertId(alertId)) return;
        var matches=incidents.findByCorrelationKeyAndStatusInAndDetectedAtBetweenOrderByDetectedAtAsc(key,
            List.of(Incident.Status.OPEN,Incident.Status.INVESTIGATING),alert.getDetectedAt().minus(window),alert.getDetectedAt().plus(window));
        Incident incident=null;
        for (var match:matches) {
            var locked=incidents.lockById(match.getId()).orElseThrow();
            entityManager.refresh(locked,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
            if (locked.getStatus()==Incident.Status.OPEN || locked.getStatus()==Incident.Status.INVESTIGATING) { incident=locked; break; }
        }
        Actor actor=Actor.system("correlation");
        if (incident==null) {
            incident=new Incident();incident.setIncidentNumber("INC-"+UUID.randomUUID().toString().toUpperCase(Locale.ROOT));
            String title=alert.getMessage(); incident.setTitle(title.substring(0,Math.min(500,title.length())));incident.setDescription(alert.getMessage());
            incident.setSeverity(switch(alert.getSeverity()){case INFO -> Incident.Severity.LOW;case WARNING -> Incident.Severity.MEDIUM;case CRITICAL -> Incident.Severity.CRITICAL;});
            incident.setStatus(Incident.Status.OPEN);incident.setSource(alert.getSource());incident.setEnvironment(alert.getEnvironment());
            incident.setAffectedServiceId(alert.getServiceId());incident.setDetectedAt(alert.getDetectedAt());incident.setCorrelationKey(key);
            incidents.saveAndFlush(incident);
            history.timeline(incident.getId(),actor,"incident.created",null,"OPEN",incident.getId(),Map.of("alertId",alertId));
            history.audit(actor,"incident.created","incident",incident.getId(),incident.getId(),null,Map.of("status","OPEN","incidentNumber",incident.getIncidentNumber()),Map.of());
            events.publish(incident.getId(),incident.getId(),new Events.IncidentCreated(incident.getId(),incident.getIncidentNumber()));
        }
        IncidentAlert link=new IncidentAlert();link.setIncidentId(incident.getId());link.setAlertId(alertId);links.saveAndFlush(link);
        history.timeline(incident.getId(),actor,"alert.attached",null,null,incident.getId(),Map.of("alertId",alertId));
        history.audit(actor,"alert.attached","incident",incident.getId(),incident.getId(),null,Map.of("alertId",alertId),Map.of());
        events.publish(incident.getId(),incident.getId(),new Events.IncidentUpdated(incident.getId(),incident.getStatus(),"Alert attached"));
    }
}
