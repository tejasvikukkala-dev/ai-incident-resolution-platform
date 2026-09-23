package com.incidentresolution.incident.service;

import com.incidentresolution.incident.dto.*;
import com.incidentresolution.incident.repository.IncidentRepository;
import com.incidentresolution.incident.mapper.IncidentMapper;
import com.incidentresolution.auth.repository.UserAccountRepository;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly=true)
public class IncidentServiceImpl implements IncidentService {
    private final IncidentRepository incidents; private final IncidentMapper mapper; private final IncidentWorkflow workflow;
    private final UserAccountRepository users; private final HistoryService history; private final EventPublisher events;
    public IncidentServiceImpl(IncidentRepository incidents,IncidentMapper mapper,IncidentWorkflow workflow,
                               UserAccountRepository users,HistoryService history,EventPublisher events) {
        this.incidents=incidents;this.mapper=mapper;this.workflow=workflow;this.users=users;this.history=history;this.events=events;
    }
    public Page<IncidentResponse> list(Pageable page) { return incidents.findAll(page).map(mapper::toResponse); }
    public IncidentResponse findById(UUID id) { return mapper.toResponse(incidents.findById(id).orElseThrow(() -> DomainException.notFound("Incident"))); }
    public IncidentResponse findByNumber(String number) { return mapper.toResponse(incidents.findByIncidentNumber(number).orElseThrow(() -> DomainException.notFound("Incident"))); }
    @Transactional public IncidentResponse changeStatus(UUID id,IncidentRequests.StatusChange request,Actor actor) {
        var incident=workflow.lock(id); IncidentTransitions.validateManual(incident.getStatus(),request.status());
        workflow.transition(incident,request.status(),actor,"Manual status change"); return mapper.toResponse(incident);
    }
    @Transactional public IncidentResponse assign(UUID id,IncidentRequests.Assignment request,Actor actor) {
        var incident=workflow.lock(id);
        if (incident.getStatus()==com.incidentresolution.incident.entity.Incident.Status.CLOSED) throw DomainException.conflict("Closed incidents cannot be assigned");
        if (request.userId()!=null) users.findById(request.userId()).filter(u -> Boolean.TRUE.equals(u.getIsActive())).orElseThrow(() -> DomainException.notFound("Active assignee"));
        var previous=new IncidentRequests.Assignment(incident.getAssignedUserId(),incident.getAssignedTeam());
        incident.setAssignedUserId(request.userId()); incident.setAssignedTeam(request.team()==null || request.team().isBlank()?null:request.team().strip());
        incidents.save(incident);
        history.audit(actor,"incident.assigned","incident",id,id,previous,request,Map.of());
        history.timeline(id,actor,"incident.assigned",null,null,id,request);
        events.publish(id,id,new Events.IncidentUpdated(id,incident.getStatus(),"Assignment changed"));
        return mapper.toResponse(incident);
    }
}
