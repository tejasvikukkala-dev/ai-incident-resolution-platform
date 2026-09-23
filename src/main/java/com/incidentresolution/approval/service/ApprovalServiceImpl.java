package com.incidentresolution.approval.service;

import com.incidentresolution.approval.dto.*;
import com.incidentresolution.approval.entity.ApprovalRequest;
import com.incidentresolution.approval.repository.ApprovalRequestRepository;
import com.incidentresolution.remediation.entity.RemediationPlan;
import com.incidentresolution.remediation.repository.RemediationPlanRepository;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.service.IncidentWorkflow;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;

@Service
public class ApprovalServiceImpl implements ApprovalService {
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediationexecution.control.ControlledRemediationService controlled;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.ai.service.GroundingGate grounding;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final ApprovalRequestRepository approvals;private final RemediationPlanRepository plans;
    private final IncidentWorkflow workflow;private final HistoryService history;private final EventPublisher events;private final ObjectMapper json;
    public ApprovalServiceImpl(ApprovalRequestRepository approvals,RemediationPlanRepository plans,IncidentWorkflow workflow,HistoryService history,EventPublisher events,ObjectMapper json) {
        this.approvals=approvals;this.plans=plans;this.workflow=workflow;this.history=history;this.events=events;this.json=json;
    }
    @Transactional(readOnly=true) public Page<ApprovalResponse> pending(Pageable page) { return approvals.findByStatus(ApprovalRequest.Status.PENDING,page).map(this::response); }
    @Transactional @PreAuthorize("hasAnyRole('ADMIN','APPROVER')")
    public ApprovalResponse renew(UUID id,ApprovalDecision request,Actor actor){
        UUID incidentId=approvals.findIncidentId(id).orElseThrow(()->DomainException.notFound("Approval"));var incident=workflow.lock(incidentId);var approval=approvals.findById(id).orElseThrow();var plan=plans.findById(approval.getRemediationPlanId()).orElseThrow();
        if(actor.userId()==null||incident.getStatus()!=Incident.Status.AWAITING_APPROVAL||plan.getStatus()!=RemediationPlan.Status.PENDING||!Set.of(ApprovalRequest.Status.PENDING,ApprovalRequest.Status.APPROVED).contains(approval.getStatus()))throw DomainException.conflict("Only an undispatched pending plan can receive renewed approval");
        var previous=json.valueToTree(response(approval));archive(approval,"BEFORE_RENEWAL",actor,request.comments());
        controlled.renew(incident,plan,approval,request.confirmedBinding(),actor,request.comments());
        approval.setStatus(ApprovalRequest.Status.PENDING);approval.setApproverUserId(null);approval.setResolvedAt(null);approval.setComments(null);approval.setRequestedAt(OffsetDateTime.now());approval.setRequestedBy(actor.userId());
        ((com.fasterxml.jackson.databind.node.ObjectNode)approval.getWorkflowSnapshot()).remove("decidedBy");approvals.saveAndFlush(approval);archive(approval,"RENEWED",actor,request.comments());
        history.audit(actor,"approval.renewed","approval",id,incidentId,previous,response(approval),Map.of("comments",request.comments(),"planVersion",plan.getVersion(),"executionDispatched",false));
        history.timeline(incidentId,actor,"approval.renewed",null,null,incidentId,Map.of("approvalId",id,"comments",request.comments(),"planVersion",plan.getVersion()));return response(approval);
    }
    private void archive(ApprovalRequest approval,String event,Actor actor,String comments){
        if(controlled!=null&&controlled.realPlan(plans.findById(approval.getRemediationPlanId()).orElseThrow())){
            try{jdbc.update("insert into approval_review_history(id,approval_id,event_type,actor_id,comments,snapshot) values(?,?,?,?,?,?::jsonb)",UUID.randomUUID(),approval.getId(),event,actor.userId(),comments,json.writeValueAsString(response(approval)));}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException("Approval history serialization failed",e);}
        }
    }
    @Transactional @PreAuthorize("hasAnyRole('ADMIN','APPROVER')")
    public ApprovalResponse decide(UUID id,boolean approved,ApprovalDecision request,Actor actor) {
        UUID incidentId=approvals.findIncidentId(id).orElseThrow(() -> DomainException.notFound("Approval"));
        var incident=workflow.lock(incidentId);
        if(approved) grounding.require(incidentId);
        var approval=approvals.findById(id).orElseThrow(() -> DomainException.notFound("Approval"));
        if (approval.getStatus()!=ApprovalRequest.Status.PENDING) throw DomainException.conflict("Approval has already been resolved");
        var plan=plans.findById(approval.getRemediationPlanId()).orElseThrow(() -> DomainException.notFound("Remediation plan"));
        if (!incidentId.equals(plan.getIncidentId()) || incident.getStatus()!=Incident.Status.AWAITING_APPROVAL || plan.getStatus()!=RemediationPlan.Status.PENDING)
            throw DomainException.conflict("Approval is not valid for the current incident and plan");
        if(controlled!=null)controlled.decide(incident,plan,approval,approved,request.confirmedBinding(),actor);
        approval.setStatus(approved?ApprovalRequest.Status.APPROVED:ApprovalRequest.Status.REJECTED);approval.setApproverUserId(actor.userId());
        approval.setComments(request.comments().strip());approval.setResolvedAt(OffsetDateTime.now());
        var snapshot=approval.getWorkflowSnapshot().deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)snapshot).put("decidedBy",actor.name());approval.setWorkflowSnapshot(snapshot);approvals.save(approval);
        if(controlled!=null&&controlled.realPlan(plan))archive(approval,approved?"APPROVED":"REJECTED",actor,request.comments());
        String action=approved?"remediation.approved":"remediation.rejected";
        history.timeline(incidentId,actor,action,null,null,incidentId,Map.of("approvalId",id,"planId",plan.getId(),"comments",request.comments()));
        history.audit(actor,action,"approval",id,incidentId,Map.of("status","PENDING"),Map.of("status",approval.getStatus()),Map.of("planId",plan.getId(),"comments",request.comments(),"binding",approval.getWorkflowSnapshot(),"planVersion",plan.getVersion(),"executionDispatched",false));
        if (approved) events.publish(incidentId,incidentId,new Events.RemediationApproved(incidentId,plan.getId(),id));
        else {
            plan.setStatus(RemediationPlan.Status.FAILED);plans.save(plan);
            workflow.transition(incident,controlled!=null&&controlled.operatorPlan(plan)?Incident.Status.FAILED:Incident.Status.ROOT_CAUSE_IDENTIFIED,actor,"Recommendation rejected; revise the plan");
            events.publish(incidentId,incidentId,new Events.RemediationRejected(incidentId,plan.getId(),id));
        }
        return response(approval);
    }
    private ApprovalResponse response(ApprovalRequest a) { return new ApprovalResponse(a.getId(),a.getIncidentId(),a.getRemediationPlanId(),a.getStatus(),a.getRequestedBy(),a.getApproverUserId(),a.getComments(),a.getRequestedAt(),a.getResolvedAt(),a.getWorkflowSnapshot()); }
}
