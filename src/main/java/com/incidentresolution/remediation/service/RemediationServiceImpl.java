package com.incidentresolution.remediation.service;

import com.incidentresolution.remediation.dto.*;
import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.remediation.repository.*;
import com.incidentresolution.approval.entity.ApprovalRequest;
import com.incidentresolution.approval.repository.ApprovalRequestRepository;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.service.*;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RemediationServiceImpl implements RemediationService {
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediationexecution.control.ControlledRemediationService controlled;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.ai.service.GroundingGate grounding;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediation.operator.OperatorTestRegistry operatorTests;
    private final RemediationPlanRepository plans;private final RemediationStepRepository steps;private final ApprovalRequestRepository approvals;
    private final IncidentWorkflow workflow;private final IncidentService incidents;private final SafeActionPolicy policy;
    private final HistoryService history;private final EventPublisher events;private final ObjectMapper json;
    public RemediationServiceImpl(RemediationPlanRepository plans,RemediationStepRepository steps,ApprovalRequestRepository approvals,
        IncidentWorkflow workflow,IncidentService incidents,SafeActionPolicy policy,HistoryService history,EventPublisher events,ObjectMapper json) {
        this.plans=plans;this.steps=steps;this.approvals=approvals;this.workflow=workflow;this.incidents=incidents;this.policy=policy;this.history=history;this.events=events;this.json=json;
    }
    @Transactional public RemediationResponse propose(UUID incidentId,RemediationRequest request,Actor actor) {
        return prepare(incidentId,request,actor,false);
    }
    @Transactional @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public RemediationResponse proposeOperatorTest(UUID incidentId,RemediationRequest request,Actor actor){return prepare(incidentId,request,actor,true);}
    private RemediationResponse prepare(UUID incidentId,RemediationRequest request,Actor actor,boolean operator){
        var incident=workflow.lock(incidentId);
        grounding.require(incidentId);
        if(operator)operatorTests.requirePreparation(incident,actor);
        else if (com.incidentresolution.remediation.operator.OperatorTestRegistry.SOURCE.equals(incident.getSource()) || incident.getStatus()!=Incident.Status.ROOT_CAUSE_IDENTIFIED) throw DomainException.conflict("Remediation requires completed analysis and no pending plan");
        String source=operator?com.incidentresolution.remediation.operator.OperatorTestRegistry.SOURCE:"AI";
        for (var step:request.steps()) {
            policy.validate(step.actionType(),step.parameters());
            if (step.rollback()!=null) policy.validate(step.rollback().actionType(),step.rollback().parameters());
        }
        RemediationPlan plan=new RemediationPlan();plan.setIncidentId(incidentId);plan.setTitle(request.title().strip());plan.setDescription(request.description());
        plan.setRiskLevel(request.riskLevel());plan.setRequiresApproval(true);plan.setCreatedBy(actor.userId());
        plan.setApprovalPolicySnapshot(json.valueToTree(Map.of("mode","DRY_RUN","expectedResult",request.expectedResult(),"allRisksRequireApproval",true,"source",source)));
        plans.saveAndFlush(plan);if(operator)operatorTests.bind(incidentId,plan.getId());int order=1;
        for (var input:request.steps()) {
            RemediationStep step=new RemediationStep();step.setRemediationPlanId(plan.getId());step.setStepOrder(order++);step.setActionType(input.actionType());
            step.setTarget(input.target());step.setParameters(json.valueToTree(input.parameters()));step.setRollbackParameters(json.valueToTree(input.rollback()));
            step.setTimeoutSeconds(input.timeoutSeconds()==null?30:input.timeoutSeconds());steps.save(step);
        }
        ApprovalRequest approval=new ApprovalRequest();approval.setIncidentId(incidentId);approval.setRemediationPlanId(plan.getId());approval.setRequestedBy(actor.userId());
        approval.setCorrelationId(incidentId);approval.setWorkflowSnapshot(json.valueToTree(Map.of("requestedBy",actor.name(),"riskLevel",request.riskLevel(),"mode","DRY_RUN","source",source)));approvals.saveAndFlush(approval);
        if(controlled!=null)controlled.proposed(incident,plan,approval,actor);
        if(!operator) workflow.transition(incident,Incident.Status.AWAITING_APPROVAL,actor,"Remediation proposed; all risks require approval");
        history.timeline(incidentId,actor,"remediation.proposed",null,null,incidentId,Map.of("planId",plan.getId()));
        history.timeline(incidentId,actor,"approval.requested",null,null,incidentId,Map.of("approvalId",approval.getId()));
        history.audit(actor,"remediation.proposed","remediation_plan",plan.getId(),incidentId,null,request,Map.of("simulated",!"KUBERNETES".equals(plan.getApprovalPolicySnapshot().path("mode").asText())));
        history.audit(actor,"approval.requested","approval",approval.getId(),incidentId,null,Map.of("status","PENDING"),Map.of("planId",plan.getId()));
        events.publish(incidentId,incidentId,new Events.RemediationRequested(incidentId,plan.getId(),approval.getId()));
        return response(plan);
    }
    @Transactional(readOnly=true) public List<RemediationResponse> list(UUID incidentId) {
        incidents.findById(incidentId);return plans.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream().map(this::response).toList();
    }
    private RemediationResponse response(RemediationPlan plan) {
        var approval=approvals.findByRemediationPlanId(plan.getId()).orElse(null);
        var items=steps.findByRemediationPlanIdOrderByStepOrderAsc(plan.getId()).stream().map(s -> new RemediationResponse.Step(s.getId(),s.getStepOrder(),s.getActionType(),s.getTarget(),s.getParameters(),s.getRollbackParameters(),s.getTimeoutSeconds())).toList();
        return new RemediationResponse(plan.getId(),plan.getIncidentId(),plan.getTitle(),plan.getDescription(),plan.getRiskLevel(),plan.getRequiresApproval(),plan.getStatus(),
            plan.getApprovalPolicySnapshot().path("expectedResult").asText(),approval==null?null:approval.getId(),approval==null?null:approval.getStatus(),items,plan.getApprovalPolicySnapshot().path("source").asText("AI"));
    }
}
