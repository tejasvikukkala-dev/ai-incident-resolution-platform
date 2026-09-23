package com.incidentresolution;

import com.incidentresolution.remediationexecution.service.*;
import com.incidentresolution.remediationexecution.entity.ExecutionRecord;
import com.incidentresolution.remediationexecution.repository.ExecutionRecordRepository;
import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.remediation.repository.*;
import com.incidentresolution.approval.entity.ApprovalRequest;
import com.incidentresolution.approval.repository.ApprovalRequestRepository;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.service.*;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.inbox.EventInbox;
import com.incidentresolution.messaging.event.Events;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class ExecutionFailureTest {
    @Test void executionFailureIsRecordedAndDoesNotResolveIncident() {
        var records=mock(ExecutionRecordRepository.class);var plans=mock(RemediationPlanRepository.class);var steps=mock(RemediationStepRepository.class);
        var approvals=mock(ApprovalRequestRepository.class);var workflow=mock(IncidentWorkflow.class);var incidents=mock(IncidentService.class);
        var executor=mock(RemediationExecutor.class);var verifier=mock(VerificationService.class);var history=mock(HistoryService.class);
        var events=mock(EventPublisher.class);var inbox=mock(EventInbox.class);
        UUID incidentId=UUID.randomUUID(),planId=UUID.randomUUID(),approvalId=UUID.randomUUID();
        Incident incident=new Incident();incident.setId(incidentId);incident.setStatus(Incident.Status.AWAITING_APPROVAL);
        RemediationPlan plan=new RemediationPlan();plan.setId(planId);plan.setIncidentId(incidentId);
        ApprovalRequest approval=new ApprovalRequest();approval.setId(approvalId);approval.setIncidentId(incidentId);approval.setRemediationPlanId(planId);approval.setStatus(ApprovalRequest.Status.APPROVED);
        when(inbox.firstDelivery(anyString(),any())).thenReturn(true);when(workflow.lock(incidentId)).thenReturn(incident);
        when(plans.findById(planId)).thenReturn(Optional.of(plan));when(approvals.findById(approvalId)).thenReturn(Optional.of(approval));
        when(steps.findByRemediationPlanIdOrderByStepOrderAsc(planId)).thenReturn(List.of());
        when(records.saveAndFlush(any())).thenAnswer(call -> {ExecutionRecord r=call.getArgument(0);r.setId(UUID.randomUUID());return r;});
        doAnswer(call -> {incident.setStatus(call.getArgument(1));return null;}).when(workflow).transition(eq(incident),any(),any(),anyString());
        when(executor.execute(any())).thenThrow(new IllegalStateException("simulated failure"));
        var service=new RemediationExecutionServiceImpl(records,plans,steps,approvals,workflow,incidents,executor,verifier,history,events,inbox,new ObjectMapper());
        org.springframework.test.util.ReflectionTestUtils.setField(service,"grounding",mock(com.incidentresolution.ai.service.GroundingGate.class));
        service.execute(UUID.randomUUID(),incidentId,planId,approvalId);
        assertThat(incident.getStatus()).isEqualTo(Incident.Status.FAILED);assertThat(plan.getStatus()).isEqualTo(RemediationPlan.Status.FAILED);
        var captured=ArgumentCaptor.forClass(ExecutionRecord.class);verify(records).save(captured.capture());
        assertThat(captured.getValue().getStatus()).isEqualTo(ExecutionRecord.Status.FAILED);
        verify(events).publish(eq(incidentId),eq(incidentId),isA(Events.RemediationFailed.class));verifyNoInteractions(verifier);
    }
    @Test void verificationFailurePreservesEvidenceAndDoesNotResolveIncident() {
        var records=mock(ExecutionRecordRepository.class);var plans=mock(RemediationPlanRepository.class);var steps=mock(RemediationStepRepository.class);
        var approvals=mock(ApprovalRequestRepository.class);var workflow=mock(IncidentWorkflow.class);var incidents=mock(IncidentService.class);
        var executor=mock(RemediationExecutor.class);var verifier=mock(VerificationService.class);var history=mock(HistoryService.class);
        var events=mock(EventPublisher.class);var inbox=mock(EventInbox.class);
        UUID incidentId=UUID.randomUUID(),planId=UUID.randomUUID(),approvalId=UUID.randomUUID();
        Incident incident=new Incident();incident.setId(incidentId);incident.setStatus(Incident.Status.AWAITING_APPROVAL);
        RemediationPlan plan=new RemediationPlan();plan.setId(planId);plan.setIncidentId(incidentId);
        ApprovalRequest approval=new ApprovalRequest();approval.setId(approvalId);approval.setIncidentId(incidentId);approval.setRemediationPlanId(planId);approval.setStatus(ApprovalRequest.Status.APPROVED);
        when(inbox.firstDelivery(anyString(),any())).thenReturn(true);when(workflow.lock(incidentId)).thenReturn(incident);
        when(plans.findById(planId)).thenReturn(Optional.of(plan));when(approvals.findById(approvalId)).thenReturn(Optional.of(approval));
        when(steps.findByRemediationPlanIdOrderByStepOrderAsc(planId)).thenReturn(List.of());
        when(records.saveAndFlush(any())).thenAnswer(call -> {ExecutionRecord r=call.getArgument(0);r.setId(UUID.randomUUID());return r;});
        doAnswer(call -> {incident.setStatus(call.getArgument(1));return null;}).when(workflow).transition(eq(incident),any(),any(),anyString());
        when(executor.execute(any())).thenReturn(Map.of("simulated",true));
        when(verifier.verify(any(),any())).thenReturn(new VerificationService.Result(false,Map.of("provider","prometheus","simulated",false,"observedLag",5000)));
        var service=new RemediationExecutionServiceImpl(records,plans,steps,approvals,workflow,incidents,executor,verifier,history,events,inbox,new ObjectMapper());
        org.springframework.test.util.ReflectionTestUtils.setField(service,"grounding",mock(com.incidentresolution.ai.service.GroundingGate.class));
        service.execute(UUID.randomUUID(),incidentId,planId,approvalId);
        assertThat(incident.getStatus()).isEqualTo(Incident.Status.FAILED);assertThat(plan.getStatus()).isEqualTo(RemediationPlan.Status.FAILED);
        var captured=ArgumentCaptor.forClass(ExecutionRecord.class);verify(records).save(captured.capture());
        assertThat(captured.getValue().getStatus()).isEqualTo(ExecutionRecord.Status.SUCCEEDED);
        assertThat(captured.getValue().getVerificationStatus()).isEqualTo(ExecutionRecord.VerificationStatus.FAILED);
        assertThat(captured.getValue().getVerificationDetails().path("observedLag").asInt()).isEqualTo(5000);
        verify(events).publish(eq(incidentId),eq(incidentId),isA(Events.RemediationFailed.class));verify(events,never()).publish(any(),any(),isA(Events.IncidentResolved.class));
    }
}
