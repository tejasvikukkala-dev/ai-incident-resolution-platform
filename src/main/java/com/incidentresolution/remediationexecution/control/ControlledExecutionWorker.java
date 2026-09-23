package com.incidentresolution.remediationexecution.control;

import com.incidentresolution.remediationexecution.control.RemediationProvider.*;
import com.incidentresolution.remediationexecution.entity.ExecutionRecord;
import com.incidentresolution.remediationexecution.repository.ExecutionRecordRepository;
import com.incidentresolution.remediationexecution.service.*;
import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.annotation.PreDestroy;

/** Durable intent is committed before each write. Uncertain operations are never automatically replayed. */
@Component
public class ControlledExecutionWorker {
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.TraceBridge traces;
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.PrometheusOperationalEvidenceProvider monitoring;
 private final ControlledRemediationService control;private final ControlStore store;private final ExecutionLock locks;
 private final ExecutionRecordRepository executions;private final EventPublisher events;private final TransactionTemplate tx;
 private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"controlled-remediation");t.setDaemon(true);return t;});private final AtomicBoolean busy=new AtomicBoolean();
 private static final Actor ACTOR=Actor.system("controlled-remediation");
 public ControlledExecutionWorker(ControlledRemediationService control,ControlStore store,ExecutionLock locks,ExecutionRecordRepository executions,EventPublisher events,PlatformTransactionManager transactions){this.control=control;this.store=store;this.locks=locks;this.executions=executions;this.events=events;this.tx=new TransactionTemplate(transactions);}
 @PreDestroy void close(){worker.shutdownNow();}
 @Scheduled(fixedDelayString="${app.remediation.poll-ms:2000}") public void poll(){
  if(!busy.compareAndSet(false,true))return;
  worker.submit(()->{try{tick();}catch(Exception ignored){/* Durable state stays pending; no exception body/credentials in logs. */}finally{busy.set(false);}});
 }
 void tick(){
  // A process crash after committing a write intent cannot safely be retried automatically.
  var stale=store.jdbc.queryForList("select id from controlled_remediations where state in ('EXECUTING','ROLLING_BACK') and updated_at<now()-interval '180 seconds' and (rollback_due_at is null)",UUID.class);
  for(UUID id:stale)tx.executeWithoutResult(s->failed(store.get(id),"UNCERTAIN_OUTCOME_REQUIRES_OPERATOR_RECONCILIATION",false));
  var due=store.jdbc.queryForList("select id from controlled_remediations where (state='APPROVED' and dispatch_requested_at is not null and due_at<=now()) or (state='VERIFYING' and due_at<=now()) or (state='ROLLING_BACK' and rollback_due_at<=now()) order by created_at limit 1",UUID.class);
  if(due.isEmpty())return;UUID id=due.get(0);var row=store.get(id);String parent=store.jdbc.queryForObject("select trace_parent from controlled_remediations where id=?",String.class,id);traces.parent(parent,row.incidentId().toString(),()->process(id));
 }
 void process(UUID id){
  var row=store.get(id);UUID token=UUID.randomUUID();
  try{locks.acquire(row.workloadKey(),token);}catch(ControlFailure e){return;}
  try{
   row=store.get(id);
   if(row.state()==ExecutionState.APPROVED&&row.dispatchRequestedAt()!=null)execute(row,token);
   else if(row.state()==ExecutionState.VERIFYING)verify(row,token,false);
   else if(row.state()==ExecutionState.ROLLING_BACK)verify(row,token,true);
  }catch(Exception e){String code=e instanceof ControlFailure?e.getMessage():"CONTROLLED_EXECUTION_FAILED";tx.executeWithoutResult(s->failed(store.get(id),code,false));}
  finally{locks.release(row.workloadKey(),token);}
 }
 private void guard(ControlStore.Row row,UUID token){if(!control.configuredReal()||!control.settings().isEnabled()||store.stopped())throw new ControlFailure("EMERGENCY_STOP_ACTIVE");locks.renew(row.workloadKey(),token);}
 private void execute(ControlStore.Row row,UUID token){
  Snapshot before;
  try{before=tx.execute(s->{var incident=control.workflow().lock(row.incidentId());var plan=control.plans().findById(row.planId()).orElseThrow();var snapshot=control.validate(row,incident,plan,true);control.requireMonitoring(incident);return snapshot;});}
  catch(ControlFailure e){tx.executeWithoutResult(s->{var current=store.get(row.id());if(current.state()==ExecutionState.APPROVED){control.move(current,ExecutionState.DENIED,ACTOR,Map.of("reason",e.getMessage()));store.jdbc.update("update controlled_remediations set failure_code=? where id=?",e.getMessage(),row.id());var i=control.workflow().lock(row.incidentId());var p=control.plans().findById(row.planId()).orElseThrow();p.setStatus(RemediationPlan.Status.FAILED);control.workflow().transition(i,control.operatorPlan(p)?Incident.Status.FAILED:Incident.Status.ROOT_CAUSE_IDENTIFIED,ACTOR,"Execution denied; a fresh plan and approval are required");}});return;}
  guard(row,token);
  String service=store.jdbc.queryForObject("select s.name from services s join incidents i on i.affected_service_id=s.id where i.id=?",String.class,row.incidentId());
  var evidence=tx.execute(s->control.requireMonitoring(control.workflow().lock(row.incidentId())));
  boolean claimed=Boolean.TRUE.equals(tx.execute(s->{
   var current=store.get(row.id());if(current.state()!=ExecutionState.APPROVED)return false;
   var incident=control.workflow().lock(row.incidentId());var plan=control.plans().findById(row.planId()).orElseThrow();
   if(incident.getStatus()!=Incident.Status.AWAITING_APPROVAL||plan.getStatus()!=RemediationPlan.Status.PENDING)throw new ControlFailure("STALE_INCIDENT_STATE");
   control.validate(current,incident,plan,true);
   control.move(current,ExecutionState.EXECUTING,ACTOR,Map.of("idempotencyKey",row.idempotencyKey(),"snapshot",before,"command",row.command()));
   var record=new ExecutionRecord();record.setIncidentId(row.incidentId());record.setRemediationPlanId(row.planId());record.setExecutorType("KUBERNETES");record.setExecutorMetadata(store.json.valueToTree(Map.of("simulated",false,"idempotencyKey",row.idempotencyKey(),"preExecutionSnapshot",before,"operationalEvidence",evidence,"approvalId",row.approvalId())));executions.saveAndFlush(record);
   store.jdbc.update("update controlled_remediations set execution_id=?,operation_started_at=?,pre_snapshot=?::jsonb,release_safe=false,lock_token=?,due_at=null where id=?",record.getId(),record.getStartedAt(),store.write(before),token,row.id());
   plan.setStatus(RemediationPlan.Status.EXECUTING);control.workflow().transition(incident,Incident.Status.REMEDIATING,ACTOR,"Human-approved restricted Kubernetes operation");return true;
  }));
  if(!claimed)return;
  var command=store.read(row.command(),Command.class);
  // If the process dies between here and the recorded result, the durable fence requires manual reconciliation.
  Snapshot after=control.provider().execute(command,before,()->guard(row,token));
  tx.executeWithoutResult(s->{
   var current=store.get(row.id());control.move(current,ExecutionState.VERIFYING,ACTOR,Map.of("kubernetesResult",after));
   Instant due=Instant.now().plusSeconds(control.verification().getSettlingSeconds()+control.verification().getWindowSeconds());
   store.jdbc.update("update controlled_remediations set post_snapshot=?::jsonb,due_at=? where id=?",store.write(after),OffsetDateTime.ofInstant(due,ZoneOffset.UTC),row.id());
   var record=executions.findById(current.executionId()).orElseThrow();record.setVerificationStatus(ExecutionRecord.VerificationStatus.VERIFYING);record.setLogs(store.json.valueToTree(Map.of("before",before,"after",after)));
   control.workflow().transition(control.workflow().lock(row.incidentId()),Incident.Status.VERIFYING,ACTOR,"Kubernetes readiness passed; waiting for monitoring window");
   events.publish(row.incidentId(),row.incidentId(),new Events.RemediationExecuted(row.incidentId(),row.planId(),record.getId()));
  });
 }
 private void verify(ControlStore.Row row,UUID token,boolean rollback){
  guard(row,token);
  tx.executeWithoutResult(s->{var incident=control.workflow().lock(row.incidentId());var plan=control.plans().findById(row.planId()).orElseThrow();String binding=control.bindingFor(row,incident,plan,store.read(row.command(),Command.class),store.read(row.approvedSnapshot(),Snapshot.class));if(!row.bindingHash().equals(binding))throw new ControlFailure("APPROVED_CRITERIA_CHANGED");});
  if(!(control.verifier() instanceof PrometheusVerificationProvider prometheus))throw new ControlFailure("REAL_MONITORING_REQUIRED");
  var result=prometheus.verifyWindow(row.incidentId(),row.executionId(),rollback?row.rollbackStartedAt():row.operationStartedAt(),rollback?row.rollbackDueAt():row.dueAt());
  boolean passed=realPass(result);
  tx.executeWithoutResult(s->{
   var record=executions.findById(row.executionId()).orElseThrow();record.setVerifiedAt(OffsetDateTime.now());
   if(!rollback){record.setVerificationDetails(store.json.valueToTree(result.details()));record.setVerificationStatus(passed?ExecutionRecord.VerificationStatus.PASSED:ExecutionRecord.VerificationStatus.FAILED);store.jdbc.update("update controlled_remediations set verification=?::jsonb where id=?",store.write(result.details()),row.id());}
   else store.jdbc.update("update controlled_remediations set rollback_result=coalesce(rollback_result,'{}'::jsonb)||jsonb_build_object('verification',?::jsonb) where id=?",store.write(result.details()),row.id());
   control.history().audit(ACTOR,rollback?"remediation.rollback_verified":"verification.completed","execution",record.getId(),row.incidentId(),null,Map.of("passed",passed),result.details());control.history().timeline(row.incidentId(),ACTOR,rollback?"remediation.rollback_verified":"verification.completed",null,null,row.incidentId(),result.details());
  });
  if(rollback){tx.executeWithoutResult(s->{var current=store.get(row.id());control.move(current,passed?ExecutionState.ROLLED_BACK:ExecutionState.ROLLBACK_FAILED,ACTOR,result.details());finishIncident(current,false,passed);store.jdbc.update("update controlled_remediations set release_safe=?,rollback_due_at=null where id=?",passed,row.id());});return;}
  if(passed){tx.executeWithoutResult(s->{control.move(store.get(row.id()),ExecutionState.SUCCEEDED,ACTOR,result.details());finishIncident(row,true,false);store.jdbc.update("update controlled_remediations set release_safe=true,due_at=null where id=?",row.id());});return;}
  control.metrics().counter("platform.remediation.verification_failures").increment();
  var command=store.read(row.command(),Command.class);
  if(command.action()!=RemediationStep.ActionType.SCALE_DEPLOYMENT){tx.executeWithoutResult(s->failed(store.get(row.id()),"RESTART_ROLLBACK_NOT_APPLICABLE_ESCALATE",false));return;}
  guard(row,token);
  tx.executeWithoutResult(s->{control.move(store.get(row.id()),ExecutionState.ROLLING_BACK,ACTOR,Map.of("reason","Monitoring did not pass; restore captured replicas"));store.jdbc.update("update controlled_remediations set rollback_started_at=now(),due_at=null where id=?",row.id());});
  Snapshot restored=control.provider().rollback(command,store.read(row.preSnapshot(),Snapshot.class),store.read(row.postSnapshot(),Snapshot.class),()->guard(row,token));
  tx.executeWithoutResult(s->{var record=executions.findById(row.executionId()).orElseThrow();record.setRollbackPerformed(true);Instant due=Instant.now().plusSeconds(control.verification().getSettlingSeconds()+control.verification().getWindowSeconds());store.jdbc.update("update controlled_remediations set rollback_result=?::jsonb,rollback_due_at=?,updated_at=now() where id=?",store.write(Map.of("kubernetesResult",restored)),OffsetDateTime.ofInstant(due,ZoneOffset.UTC),row.id());control.history().audit(ACTOR,"remediation.rollback_api_completed","execution",row.executionId(),row.incidentId(),null,null,Map.of("snapshot",restored));});
 }
 static boolean realPass(VerificationService.Result r){return r.passed()&&"prometheus".equals(r.details().get("provider"))&&Boolean.FALSE.equals(r.details().get("simulated"))&&"PASSED".equals(r.details().get("decision"));}
 private void failed(ControlStore.Row row,String reason,boolean safe){
  if(Set.of(ExecutionState.SUCCEEDED,ExecutionState.FAILED,ExecutionState.ROLLED_BACK,ExecutionState.ROLLBACK_FAILED,ExecutionState.DENIED).contains(row.state()))return;
  var next=row.state()==ExecutionState.ROLLING_BACK?ExecutionState.ROLLBACK_FAILED:row.state()==ExecutionState.APPROVED?ExecutionState.DENIED:ExecutionState.FAILED;
  control.move(row,next,ACTOR,Map.of("reason",reason,"operatorReconciliationRequired",!safe));store.jdbc.update("update controlled_remediations set failure_code=?,due_at=null,rollback_due_at=null,release_safe=? where id=?",reason,row.executionId()==null?row.releaseSafe():safe,row.id());
  if(row.executionId()!=null)finishIncident(row,false,false);
  else {var incident=control.workflow().lock(row.incidentId());var plan=control.plans().findById(row.planId()).orElseThrow();plan.setStatus(RemediationPlan.Status.FAILED);if(incident.getStatus()==Incident.Status.AWAITING_APPROVAL)control.workflow().transition(incident,control.operatorPlan(plan)?Incident.Status.FAILED:Incident.Status.ROOT_CAUSE_IDENTIFIED,ACTOR,"Execution denied; revise the plan");}
 }
 private void finishIncident(ControlStore.Row row,boolean success,boolean rolledBack){
  var incident=control.workflow().lock(row.incidentId());var plan=control.plans().findById(row.planId()).orElseThrow();var record=executions.findById(row.executionId()).orElseThrow();
  record.setStatus(success?ExecutionRecord.Status.SUCCEEDED:rolledBack?ExecutionRecord.Status.ROLLED_BACK:ExecutionRecord.Status.FAILED);record.setCompletedAt(OffsetDateTime.now());if(!success)record.setVerificationStatus(ExecutionRecord.VerificationStatus.FAILED);
  plan.setStatus(success?RemediationPlan.Status.COMPLETED:RemediationPlan.Status.FAILED);
  control.workflow().transition(incident,success?Incident.Status.RESOLVED:Incident.Status.FAILED,ACTOR,success?"Real monitoring verification passed":rolledBack?"Rollback verified; incident remains escalated":"Controlled remediation requires operator investigation");
  if(success)events.publish(row.incidentId(),row.incidentId(),new Events.IncidentResolved(row.incidentId(),row.executionId()));
  else events.publish(row.incidentId(),row.incidentId(),new Events.RemediationFailed(row.incidentId(),row.planId(),row.executionId(),"Controlled remediation did not pass"));
 }
}
