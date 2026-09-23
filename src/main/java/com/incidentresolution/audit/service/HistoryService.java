package com.incidentresolution.audit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.audit.entity.AuditEntry;
import com.incidentresolution.audit.repository.AuditEntryRepository;
import com.incidentresolution.incident.entity.IncidentTimeline;
import com.incidentresolution.incident.repository.IncidentTimelineRepository;
import com.incidentresolution.common.model.Actor;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class HistoryService {
    private final AuditEntryRepository audits;
    private final IncidentTimelineRepository timeline;
    private final ObjectMapper json;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    private com.fasterxml.jackson.databind.JsonNode sourced(UUID incident, Object value) {
        var node=json.valueToTree(value);
        if(jdbc!=null && Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from operator_local_tests where incident_id=?)",Boolean.class,incident))) {
            com.fasterxml.jackson.databind.node.ObjectNode object=node instanceof com.fasterxml.jackson.databind.node.ObjectNode o ? o : json.createObjectNode().set("detail",node);
            object.put("source","OPERATOR_INITIATED_LOCAL_TEST"); return object;
        }
        return node;
    }
    public HistoryService(AuditEntryRepository audits, IncidentTimelineRepository timeline, ObjectMapper json) {
        this.audits = audits; this.timeline = timeline; this.json = json;
    }
    public void audit(Actor actor, String action, String type, UUID id, UUID correlationId,
                      Object previous, Object next, Object metadata) {
        AuditEntry entry = new AuditEntry();
        entry.setActorUserId(actor.userId()); entry.setActorService(actor.name()); entry.setAction(action);
        entry.setEntityType(type); entry.setEntityId(id); entry.setCorrelationId(correlationId);
        entry.setPreviousState(json.valueToTree(previous)); entry.setNewState(json.valueToTree(next));
        entry.setMetadata(sourced(correlationId,metadata)); audits.save(entry);
    }
    public void timeline(UUID incidentId, Actor actor, String type, String previous, String next,
                         UUID correlationId, Object detail) {
        IncidentTimeline entry = new IncidentTimeline();
        entry.setIncidentId(incidentId); entry.setActorUserId(actor.userId()); entry.setEntryType(type);
        entry.setPreviousState(previous); entry.setNewState(next);
        entry.setPayload(sourced(incidentId,Map.of("actor", actor.name(), "correlationId", correlationId, "detail", detail)));
        timeline.save(entry);
    }
}
