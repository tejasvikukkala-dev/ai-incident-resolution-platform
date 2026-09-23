package com.incidentresolution.remediationexecution.service;

import com.incidentresolution.remediationexecution.entity.ExecutionRecord;
import com.incidentresolution.remediationexecution.dto.ExecutionResponse;
import com.incidentresolution.remediationexecution.repository.ExecutionRecordRepository;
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
import com.incidentresolution.messaging.inbox.EventInbox;
import com.incidentresolution.messaging.event.Events;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RemediationExecutionServiceImpl implements RemediationExecutionService {
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediationexecution.control.ControlledRemediationService controlled;
    @org.springframework.beans.factory.annotation.Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.ai.service.GroundingGate grounding;
    @org.springframework.beans.factory.annotation.Autowired private VerificationProperties verificationConfig;
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.TraceBridge traces;
    private final ExecutionRecordRepository executions;private final RemediationPlanRepository plans;private final RemediationStepRepository steps;
    private final ApprovalRequestRepository approvals;private final IncidentWorkflow workflow;private final IncidentService incidents;
    private final RemediationExecutor executor;private final VerificationService verifier;private final HistoryService history;
    private final EventPublisher events;private final EventInbox inbox;private final ObjectMapper json;
    public RemediationExecutionServiceImpl(ExecutionRecordRepository executions,RemediationPlanRepository plans,RemediationStepRepository steps,
        ApprovalRequestRepository approvals,IncidentWorkflow workflow,IncidentService incidents,RemediationExecutor executor,
        VerificationService verifier,HistoryService history,EventPublisher events,EventInbox inbox,ObjectMapper json) {
        this.executions=executions;this.plans=plans;this.steps=steps;this.approvals=approvals;this.workflow=workflow;this.incidents=incidents;
        this.executor=executor;this.verifier=verifier;this.history=history;this.events=events;this.inbox=inbox;this.json=json;
    }
    @Transactional public void execute(UUID eventId,UUID incidentId,UUID planId,UUID approvalId) {
        if (!inbox.firstDelivery("execution-v1",eventId)) return;
        var incident=workflow.lock(incidentId);
        grounding.require(incidentId);
        var plan=plans.findById(planId).orElseThrow(() -> DomainException.notFound("Remediation plan"));
        var approval=approvals.findById(approvalId).orElseThrow(() -> DomainException.notFound("Approval"));
        if (!incidentId.equals(plan.getIncidentId()) || !incidentId.equals(approval.getIncidentId()) || !planId.equals(approval.getRemediationPlanId())
            || approval.getStatus()!=ApprovalRequest.Status.APPROVED) throw DomainException.conflict("Execution requires matching persisted approval");
        if (controlled!=null && (controlled.realPlan(plan)||controlled.hasControl(plan.getId()))) return; // Approval events are informational for real remediation; explicit dispatch is mandatory.
        if (executions.existsByRemediationPlanId(planId)) return;
        if (plan.getStatus()!=RemediationPlan.Status.PENDING || incident.getStatus()!=Incident.Status.AWAITING_APPROVAL)
            throw DomainException.conflict("Plan is not ready for execution");
        Actor actor=Actor.system("dry-run-executor");
        workflow.transition(incident,Incident.Status.REMEDIATING,actor,"Approved dry-run execution");plan.setStatus(RemediationPlan.Status.EXECUTING);
        ExecutionRecord record=new ExecutionRecord();record.setIncidentId(incidentId);record.setRemediationPlanId(planId);record.setExecutorType("DRY_RUN");
        record.setExecutorMetadata(json.valueToTree(Map.of("simulated",true,"approvalId",approvalId)));executions.saveAndFlush(record);
        Map<String,Object> executionLogs;
        try { executionLogs=executor.execute(steps.findByRemediationPlanIdOrderByStepOrderAsc(planId)); }
        catch (RuntimeException exception) { fail(incident,plan,record,actor,"Dry-run executor failed"); return; }
        record.setStatus(ExecutionRecord.Status.SUCCEEDED);record.setCompletedAt(OffsetDateTime.now());record.setLogs(json.valueToTree(executionLogs));
        history.timeline(incidentId,actor,"remediation.executed",null,null,incidentId,Map.of("executionId",record.getId(),"simulated",true));
        history.audit(actor,"remediation.executed","execution",record.getId(),incidentId,Map.of("status","RUNNING"),Map.of("status","SUCCEEDED"),executionLogs);
        events.publish(incidentId,incidentId,new Events.RemediationExecuted(incidentId,planId,record.getId()));
        workflow.transition(incident,Incident.Status.VERIFYING,actor,"Simulated execution completed");record.setVerificationStatus(ExecutionRecord.VerificationStatus.VERIFYING);
        if(verifier instanceof PrometheusVerificationProvider){
            jdbc.update("insert into verification_jobs(execution_id,due_at,trace_parent) values(?,?,?)",record.getId(),record.getStartedAt().plusSeconds(verificationConfig.getSettlingSeconds()+verificationConfig.getWindowSeconds()),traces.capture());
            executions.save(record);return;
        }
        completeVerification(incident,plan,record,actor);
    }
    @Transactional public void finishPendingVerification(UUID executionId){
        var jobs=jdbc.queryForList("select * from verification_jobs where execution_id=? and status='PENDING' and due_at<=now() for update skip locked",executionId);if(jobs.isEmpty())return;
        var record=executions.findById(executionId).orElseThrow();var incident=workflow.lock(record.getIncidentId());var plan=plans.findById(record.getRemediationPlanId()).orElseThrow();
        if(incident.getStatus()==Incident.Status.VERIFYING)traces.parent((String)jobs.get(0).get("trace_parent"),incident.getId().toString(),()->completeVerification(incident,plan,record,Actor.system("monitoring-verifier")));
        jdbc.update("update verification_jobs set status='COMPLETED',completed_at=now() where execution_id=?",executionId);
    }
    private void completeVerification(Incident incident,RemediationPlan plan,ExecutionRecord record,Actor actor){
        UUID incidentId=incident.getId(),planId=plan.getId();
        VerificationService.Result verification;
        try { verification=verifier.verify(incidentId,record.getId()); }
        catch (RuntimeException exception) { fail(incident,plan,record,actor,"Verification provider failed"); return; }
        record.setVerifiedAt(OffsetDateTime.now());record.setVerificationDetails(json.valueToTree(verification.details()));
        record.setVerificationStatus(verification.passed()?ExecutionRecord.VerificationStatus.PASSED:ExecutionRecord.VerificationStatus.FAILED);
        history.timeline(incidentId,actor,"verification.completed",null,null,incidentId,Map.of("executionId",record.getId(),"passed",verification.passed(),"simulated",verification.details().getOrDefault("simulated",false)));
        history.audit(actor,"verification.completed","execution",record.getId(),incidentId,null,Map.of("verificationStatus",record.getVerificationStatus()),verification.details());
        if (!verification.passed()) { fail(incident,plan,record,actor,"Verification did not pass"); return; }
        plan.setStatus(RemediationPlan.Status.COMPLETED);plans.save(plan);executions.save(record);
        workflow.transition(incident,Incident.Status.RESOLVED,actor,"Configured verification checks passed; execution was dry-run");
        history.timeline(incidentId,actor,"incident.resolved",null,"RESOLVED",incidentId,Map.of("executionId",record.getId(),"simulated",true));
        history.audit(actor,"incident.resolved","incident",incidentId,incidentId,Map.of("status","VERIFYING"),Map.of("status","RESOLVED"),Map.of("simulated",true));
        events.publish(incidentId,incidentId,new Events.IncidentResolved(incidentId,record.getId()));
    }
    private void fail(Incident incident,RemediationPlan plan,ExecutionRecord record,Actor actor,String reason) {
        if (record.getStatus()==ExecutionRecord.Status.RUNNING) record.setStatus(ExecutionRecord.Status.FAILED);
        record.setCompletedAt(OffsetDateTime.now());record.setVerificationStatus(ExecutionRecord.VerificationStatus.FAILED);
        if(record.getVerificationDetails()==null)record.setVerificationDetails(json.valueToTree(Map.of("reason",reason)));executions.save(record);
        plan.setStatus(RemediationPlan.Status.FAILED);plans.save(plan);
        workflow.transition(incident,Incident.Status.FAILED,actor,reason);
        history.timeline(incident.getId(),actor,"remediation.failed",null,null,incident.getId(),Map.of("executionId",record.getId(),"reason",reason));
        history.audit(actor,"remediation.failed","execution",record.getId(),incident.getId(),null,Map.of("status",record.getStatus()),Map.of("reason",reason));
        events.publish(incident.getId(),incident.getId(),new Events.RemediationFailed(incident.getId(),plan.getId(),record.getId(),reason));
    }
    @Transactional(readOnly=true) public List<ExecutionResponse> list(UUID incidentId) {
        incidents.findById(incidentId);return executions.findByIncidentIdOrderByStartedAtAsc(incidentId).stream().map(e -> new ExecutionResponse(e.getId(),e.getIncidentId(),e.getRemediationPlanId(),e.getStatus(),e.getExecutorType(),e.getStartedAt(),e.getCompletedAt(),e.getVerificationStatus(),e.getVerifiedAt(),e.getLogs(),e.getVerificationDetails())).toList();
    }
}
