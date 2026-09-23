package com.incidentresolution.remediationexecution.control;

import com.fasterxml.jackson.databind.*;
import com.incidentresolution.remediationexecution.control.RemediationProvider.*;
import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.remediation.repository.*;
import com.incidentresolution.approval.entity.ApprovalRequest;
import com.incidentresolution.approval.repository.ApprovalRequestRepository;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.service.IncidentWorkflow;
import com.incidentresolution.remediationexecution.service.*;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.common.model.Actor;
import java.time.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.micrometer.core.instrument.MeterRegistry;

@Service
public class ControlledRemediationService {
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.TraceBridge traces;
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.ai.service.GroundingGate grounding;
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.remediation.operator.OperatorTestRegistry operatorTests;
 @org.springframework.beans.factory.annotation.Autowired private ExecutionLock executionLocks;
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.PrometheusOperationalEvidenceProvider monitoring;
 final ControlStore store;final RemediationSettings settings;final KubernetesRemediationProvider provider;final RemediationPolicyEngine policy;
 final RemediationPlanRepository plans;final RemediationStepRepository steps;final ApprovalRequestRepository approvals;final IncidentWorkflow workflow;
 final VerificationProperties verification;final VerificationService verifier;final HistoryService history;final MeterRegistry metrics;
 public ControlledRemediationService(ControlStore store,RemediationSettings settings,KubernetesRemediationProvider provider,RemediationPolicyEngine policy,RemediationPlanRepository plans,RemediationStepRepository steps,ApprovalRequestRepository approvals,IncidentWorkflow workflow,VerificationProperties verification,VerificationService verifier,HistoryService history,MeterRegistry metrics){this.store=store;this.settings=settings;this.provider=provider;this.policy=policy;this.plans=plans;this.steps=steps;this.approvals=approvals;this.workflow=workflow;this.verification=verification;this.verifier=verifier;this.history=history;this.metrics=metrics;}
 RemediationSettings settings(){return settings;}
 KubernetesRemediationProvider provider(){return provider;}
 RemediationPlanRepository plans(){return plans;}
 IncidentWorkflow workflow(){return workflow;}
 VerificationProperties verification(){return verification;}
 VerificationService verifier(){return verifier;}
 HistoryService history(){return history;}
 MeterRegistry metrics(){return metrics;}
 public boolean configuredReal(){return "kubernetes".equals(settings.getProvider());}
 public boolean hasControl(UUID plan){return store.byPlan(plan)!=null;}
 public boolean realPlan(RemediationPlan plan){return "KUBERNETES".equals(plan.getApprovalPolicySnapshot().path("mode").asText());}
 @Transactional public void proposed(Incident incident,RemediationPlan plan,ApprovalRequest approval,Actor actor){
  if(!configuredReal())return;
  var mode=plan.getApprovalPolicySnapshot().deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)mode).put("mode","KUBERNETES");plan.setApprovalPolicySnapshot(mode);plans.saveAndFlush(plan);
  var command=command(plan.getId());var snapshot=provider.snapshot(command);var decision=evaluate(incident,plan,command,snapshot,false);
  Instant expiry=Instant.now().plusSeconds(settings.getApprovalSeconds()).truncatedTo(java.time.temporal.ChronoUnit.MICROS);UUID id=UUID.randomUUID();UUID idempotency=UUID.randomUUID();String binding=strongBinding(incident,plan,command,snapshot,expiry,idempotency,plan.getVersion());
  store.jdbc.update("insert into controlled_remediations(id,plan_id,incident_id,approval_id,idempotency_key,state,environment,workload_key,command,approved_snapshot,binding_hash,approval_expires_at,policy,binding_version,bound_plan_version) values(?,?,?,?,?,'REQUESTED',?,?,?::jsonb,?::jsonb,?,?,?::jsonb,2,?)",id,plan.getId(),incident.getId(),approval.getId(),idempotency,incident.getEnvironment(),key(incident,command),store.write(command),store.write(snapshot),binding,OffsetDateTime.ofInstant(expiry,ZoneOffset.UTC),store.write(decision),plan.getVersion());
  metrics.counter("platform.remediation.control","state","REQUESTED").increment();
  history.audit(actor,"remediation.control.requested","execution_request",id,incident.getId(),null,Map.of("state","REQUESTED"),Map.of("command",command,"idempotencyKey",store.get(id).idempotencyKey()));
  move(store.get(id),ExecutionState.POLICY_CHECKED,actor,Map.of("policy",decision));move(store.get(id),ExecutionState.AWAITING_APPROVAL,actor,Map.of("bindingHash",binding));
  var flow=approval.getWorkflowSnapshot().deepCopy();((com.fasterxml.jackson.databind.node.ObjectNode)flow).put("mode","KUBERNETES").put("bindingHash",binding).put("approvalExpiresAt",expiry.toString()).put("bindingVersion",2).put("planVersion",plan.getVersion());approval.setWorkflowSnapshot(flow);approvals.save(approval);
 }
 public Command command(UUID planId){
  var all=steps.findByRemediationPlanIdOrderByStepOrderAsc(planId);if(all.size()!=1)throw new ControlFailure("REAL_PLAN_REQUIRES_EXACTLY_ONE_ACTION");
  var s=all.get(0);var p=s.getParameters();
  String deployment=s.getActionType()==RemediationStep.ActionType.RESTART_POD?s.getTarget():p.path("deployment").asText();
  if(s.getActionType()==RemediationStep.ActionType.SCALE_DEPLOYMENT&&!deployment.equals(s.getTarget()))throw new ControlFailure("TARGET_PARAMETER_MISMATCH");
  var command=new Command(s.getActionType(),p.path("namespace").asText(),deployment,p.path("pod").isTextual()?p.path("pod").asText():null,p.path("replicas").asText().matches("[0-9]{1,3}")?Integer.valueOf(p.path("replicas").asText()):null);policy.validateTarget(command);return command;
 }
 @Transactional public void decide(Incident incident,RemediationPlan plan,ApprovalRequest approval,boolean accepted,String confirmedBinding,Actor actor){
  if(!realPlan(plan))return;var row=store.byPlan(plan.getId());if(row==null)throw new ControlFailure("CONTROL_RECORD_REQUIRED");
  if(actor.userId()==null)throw new ControlFailure("PERSISTED_HUMAN_APPROVER_REQUIRED");
  if(!accepted){move(row,ExecutionState.DENIED,actor,Map.of("reason","HUMAN_REJECTED"));return;}
  if(actor.userId()==null||confirmedBinding==null||!MessageDigest.isEqual(row.bindingHash().getBytes(StandardCharsets.US_ASCII),confirmedBinding.getBytes(StandardCharsets.US_ASCII)))throw new ControlFailure("EXPLICIT_BOUND_CONFIRMATION_REQUIRED");
  var current=validate(row,incident,plan,false);move(row,ExecutionState.APPROVED,actor,Map.of("bindingHash",row.bindingHash(),"approvalId",approval.getId()));
  store.jdbc.update("update controlled_remediations set policy=?::jsonb where id=?",store.write(evaluate(incident,plan,command(plan.getId()),current,true)),row.id());
  store.jdbc.update("update controlled_remediations set approved_at=now() where id=?",row.id());
 }
 /** Legacy approval events cannot enqueue real work. Kept fail-closed for old callers. */
 @Deprecated public void enqueue(Incident incident,RemediationPlan plan,ApprovalRequest approval){throw new ControlFailure("EXPLICIT_DISPATCH_REQUIRED");}
 public record DispatchRequest(@jakarta.validation.constraints.NotNull UUID idempotencyKey,@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=64) String confirmedBinding,@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=2000) String comments){}
 @Transactional @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
 public ControlStore.Row dispatch(UUID id,DispatchRequest request,Actor actor){
  var first=store.get(id);var incident=workflow.lock(first.incidentId());var row=store.get(id);var plan=plans.findById(row.planId()).orElseThrow();
  if(actor.userId()==null||!row.idempotencyKey().equals(request.idempotencyKey())||!row.bindingHash().equals(request.confirmedBinding()))throw new ControlFailure("EXPLICIT_BOUND_DISPATCH_REQUIRED");
  if(row.dispatchRequestedAt()!=null)return row; // Same durable request: do not schedule another action.
  if(row.state()!=ExecutionState.APPROVED||row.operationStartedAt()!=null)throw new ControlFailure("APPROVED_UNDISPATCHED_PLAN_REQUIRED");
  UUID token=UUID.randomUUID();executionLocks.acquire(row.workloadKey(),token);
  try{
   validate(row,incident,plan,true);var evidence=requireMonitoring(incident);executionLocks.renew(row.workloadKey(),token);
   store.jdbc.update("update controlled_remediations set dispatch_requested_at=now(),dispatch_requested_by=?,due_at=now(),trace_parent=?,updated_at=now() where id=? and dispatch_requested_at is null",actor.userId(),traces.capture(),id);
   history.audit(actor,"remediation.dispatch.requested","execution_request",id,incident.getId(),null,Map.of("idempotencyKey",row.idempotencyKey(),"bindingHash",row.bindingHash()),Map.of("comments",request.comments(),"monitoring",evidence,"planVersion",row.boundPlanVersion()));
   history.timeline(incident.getId(),actor,"remediation.dispatch.requested",null,null,incident.getId(),Map.of("controlId",id,"comments",request.comments()));return store.get(id);
  }finally{executionLocks.release(row.workloadKey(),token);}
 }
 public List<com.incidentresolution.observability.OperationalEvidenceProvider.Evidence> requireMonitoring(Incident incident){
  String service=store.jdbc.queryForObject("select name from services where id=?",String.class,incident.getAffectedServiceId());Instant end=Instant.now();
  var evidence=monitoring.collect(service,incident.getEnvironment(),end.minusSeconds(verification.getWindowSeconds()),end);
  if(evidence==null)throw new ControlFailure("MONITORING_PREREQUISITES_MISSING");
  for(var check:verification.getChecks().entrySet())if(check.getValue().isRequired()){
   var metric=evidence.stream().filter(e->e.metric().equals(check.getKey())).findFirst().orElseThrow(()->new ControlFailure("MONITORING_PREREQUISITES_MISSING"));
   if(metric.value()==null||!Double.isFinite(metric.value())||metric.samples()<Math.max(2,verification.getWindowSeconds()/5+1)||metric.observedAt()==null||metric.observedAt().isBefore(end.minusSeconds(verification.getWindowSeconds())))throw new ControlFailure("MONITORING_PREREQUISITES_MISSING");
  }return evidence;
 }
 public void renew(Incident incident,RemediationPlan plan,ApprovalRequest approval,String confirmedBinding,Actor actor,String comments){
  var row=store.byPlan(plan.getId());
  if(row==null||actor.userId()==null||!realPlan(plan)||!configuredReal()||row.operationStartedAt()!=null||row.dispatchRequestedAt()!=null||!Set.of(ExecutionState.AWAITING_APPROVAL,ExecutionState.APPROVED).contains(row.state()))throw new ControlFailure("UNDISPATCHED_APPROVAL_REQUIRED");
  if(!row.bindingHash().equals(confirmedBinding))throw new ControlFailure("EXPLICIT_BOUND_CONFIRMATION_REQUIRED");
  grounding.require(incident.getId());var current=checkBinding(row,incident,plan,false);
  if(evaluate(incident,plan,command(plan.getId()),current,false,false).decision()==RemediationPolicyEngine.Decision.DENY)throw new ControlFailure("POLICY_DENIED");
  Instant expiry=Instant.now().plusSeconds(settings.getApprovalSeconds()).truncatedTo(java.time.temporal.ChronoUnit.MICROS);
  String next=strongBinding(incident,plan,command(plan.getId()),current,expiry,row.idempotencyKey(),plan.getVersion());
  if(row.state()==ExecutionState.APPROVED)move(row,ExecutionState.AWAITING_APPROVAL,actor,Map.of("reason","EXPLICIT_APPROVAL_RENEWAL"));
  store.jdbc.update("update controlled_remediations set binding_hash=?,binding_version=2,bound_plan_version=?,approved_snapshot=?::jsonb,approval_expires_at=?,approved_at=null,due_at=null,updated_at=now() where id=?",next,plan.getVersion(),store.write(current),OffsetDateTime.ofInstant(expiry,ZoneOffset.UTC),row.id());
  var flow=(com.fasterxml.jackson.databind.node.ObjectNode)approval.getWorkflowSnapshot().deepCopy();flow.put("renewedBy",actor.name()).put("bindingHash",next).put("approvalExpiresAt",expiry.toString()).put("planVersion",plan.getVersion()).put("bindingVersion",2);approval.setWorkflowSnapshot(flow);
 }
 Snapshot checkBinding(ControlStore.Row row,Incident incident,RemediationPlan plan,boolean checkExpiry){
  if(checkExpiry&&!row.approvalExpiresAt().isAfter(Instant.now()))throw new ControlFailure("STALE_APPROVAL");
  if(row.bindingVersion()>=2&&!Objects.equals(row.boundPlanVersion(),plan.getVersion()))throw new ControlFailure("STALE_PLAN_VERSION");
  var command=command(plan.getId());var approved=store.read(row.approvedSnapshot(),Snapshot.class);var current=provider.snapshot(command);
  KubernetesRemediationProvider.sameRevision(approved,current);
  if(!approved.context().equals(current.context()))throw new ControlFailure("STALE_WORKLOAD_APPROVAL");
  if(command.action()==RemediationStep.ActionType.RESTART_POD&&approved.pods().stream().filter(p->p.name().equals(command.pod())).noneMatch(p->current.pods().stream().anyMatch(n->n.uid().equals(p.uid()))))throw new ControlFailure("STALE_POD_APPROVAL");
  if(!row.bindingHash().equals(bindingFor(row,incident,plan,command,approved)))throw new ControlFailure("STALE_PLAN_APPROVAL");
  return current;
 }
 Snapshot validate(ControlStore.Row row,Incident incident,RemediationPlan plan,boolean persistedApproval){
  grounding.require(incident.getId());
  if(!configuredReal()||!realPlan(plan))throw new ControlFailure("PROVIDER_MODE_CHANGED");
  if(row.bindingVersion()<2)throw new ControlFailure("APPROVAL_RENEWAL_REQUIRED");
  var command=command(plan.getId());var current=checkBinding(row,incident,plan,true);
  if(persistedApproval){var a=approvals.findById(row.approvalId()).orElseThrow();if(a.getStatus()!=ApprovalRequest.Status.APPROVED||a.getApproverUserId()==null||!plan.getId().equals(a.getRemediationPlanId())||!row.bindingHash().equals(a.getWorkflowSnapshot().path("bindingHash").asText()))throw new ControlFailure("MATCHING_HUMAN_APPROVAL_REQUIRED");}
  var result=evaluate(incident,plan,command,current,persistedApproval,persistedApproval);store.jdbc.update("update controlled_remediations set policy=?::jsonb where id=?",store.write(result),row.id());
  if(result.decision()==RemediationPolicyEngine.Decision.DENY)throw new ControlFailure("POLICY_DENIED");
  if(!(verifier instanceof PrometheusVerificationProvider)||!"prometheus".equals(verification.getProvider())||verification.getChecks().values().stream().noneMatch(VerificationProperties.Check::isRequired))throw new ControlFailure("REAL_MONITORING_REQUIRED");
  return current;
 }
 RemediationPolicyEngine.Result evaluate(Incident incident,RemediationPlan plan,Command c,Snapshot s,boolean approved){return evaluate(incident,plan,c,s,approved,true);}
 RemediationPolicyEngine.Result evaluate(Incident incident,RemediationPlan plan,Command c,Snapshot s,boolean approved,boolean execution){
  String service=store.jdbc.queryForObject("select name from services where id=?",String.class,incident.getAffectedServiceId());
  var confidence=store.jdbc.queryForList("select confidence_score from rca_reports where incident_id=? order by generated_at desc limit 1",Double.class,incident.getId());
  Integer attempts=store.jdbc.queryForObject("select count(*) from controlled_remediations where incident_id=? and operation_started_at is not null",Integer.class,incident.getId());
  var last=store.jdbc.queryForObject("select max(operation_started_at) from controlled_remediations where workload_key=?",java.sql.Timestamp.class,key(incident,c));
  var source=source(plan);boolean authorized=source==RemediationPolicyEngine.Source.OPERATOR_INITIATED_LOCAL_TEST&&operatorTests.authorized(incident,plan);
  var input=new RemediationPolicyEngine.Input(incident.getEnvironment(),service,plan.getRiskLevel().name(),confidence.isEmpty()?null:confidence.get(0),incident.getStatus().name(),c,s,attempts,last==null?null:last.toInstant(),approved,store.stopped(),source,authorized);
  var result=execution?policy.evaluate(input):policy.evaluateApproval(input);
  if(store.jdbc.queryForObject("select count(*) from controlled_remediations where workload_key=? and release_safe=false",Integer.class,key(incident,c))>0)return new RemediationPolicyEngine.Result(RemediationPolicyEngine.Decision.DENY,List.of("WORKLOAD_FENCED"),source);
  return result;
 }
 public Map<String,Object> criteria(){Map<String,Object> checks=new TreeMap<>();verification.getChecks().forEach((name,c)->checks.put(name,Map.of("query",c.getQuery(),"threshold",c.getThreshold(),"required",c.isRequired(),"unit",c.getUnit())));return Map.of("provider",verification.getProvider(),"baseUrl",verification.getBaseUrl(),"windowSeconds",verification.getWindowSeconds(),"settlingSeconds",verification.getSettlingSeconds(),"checks",checks,"missingData","INSUFFICIENT_DATA; never resolve");}
 String binding(Incident incident,RemediationPlan plan,Command command,Snapshot snapshot,Instant expiry,UUID idempotency){
  Map<String,Object> input=new TreeMap<>();input.put("plan",plan.getId());input.put("description",plan.getDescription());input.put("title",plan.getTitle());input.put("approvalPolicy",plan.getApprovalPolicySnapshot());input.put("risk",plan.getRiskLevel());input.put("environment",incident.getEnvironment());input.put("serviceId",incident.getAffectedServiceId());input.put("command",command);input.put("uid",snapshot.uid());input.put("generation",snapshot.generation());input.put("replicas",snapshot.replicas());input.put("endpoint",snapshot.endpoint());input.put("identity",snapshot.identity());input.put("expiry",expiry);input.put("criteria",criteria());
  input.put("bounds",List.of(settings.getMinReplicas(),settings.getMaxReplicas(),settings.getMaxScaleDelta(),settings.getMaxAttempts(),settings.getCooldownSeconds(),settings.getReadinessSeconds()));
  input.put("allowlist",List.of(new TreeSet<>(settings.getAllowedNamespaces()),new TreeSet<>(settings.getAllowedDeployments()),new TreeSet<>(settings.getAllowedServices())));
  if(command.action()==RemediationStep.ActionType.RESTART_POD)input.put("pod",snapshot.pods().stream().filter(p->p.name().equals(command.pod())).toList());
  if(source(plan)==RemediationPolicyEngine.Source.OPERATOR_INITIATED_LOCAL_TEST){input.put("operatorOrigin",operatorTests.binding(plan.getId()));input.put("idempotencyKey",idempotency);input.put("incidentSource",incident.getSource());}
  input.put("analysis",store.jdbc.queryForList("select id,confidence_score from rca_reports where incident_id=? order by generated_at desc limit 1",incident.getId()));
  input.put("steps",steps.findByRemediationPlanIdOrderByStepOrderAsc(plan.getId()).stream().map(s->Map.of("parameters",s.getParameters(),"rollback",s.getRollbackParameters(),"timeout",s.getTimeoutSeconds(),"target",s.getTarget())).toList());
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(store.write(canonical(store.json.valueToTree(input))).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new ControlFailure("APPROVAL_BINDING_FAILED");}
 }
 String strongBinding(Incident incident,RemediationPlan plan,Command command,Snapshot snapshot,Instant expiry,UUID idempotency,Integer version){
  var value=Map.of("legacyBinding",binding(incident,plan,command,snapshot,expiry,idempotency),"planVersion",version,"context",snapshot.context(),"source",source(plan),"idempotencyKey",idempotency);
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(store.write(canonical(store.json.valueToTree(value))).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new ControlFailure("APPROVAL_BINDING_FAILED");}
 }
 String bindingFor(ControlStore.Row row,Incident incident,RemediationPlan plan,Command command,Snapshot snapshot){return row.bindingVersion()>=2?strongBinding(incident,plan,command,snapshot,row.approvalExpiresAt(),row.idempotencyKey(),row.boundPlanVersion()):binding(incident,plan,command,snapshot,row.approvalExpiresAt(),row.idempotencyKey());}
 private Object canonical(JsonNode n){if(n.isObject()){Map<String,Object> sorted=new TreeMap<>();n.fields().forEachRemaining(e->sorted.put(e.getKey(),canonical(e.getValue())));return sorted;}if(n.isArray()){List<Object> list=new ArrayList<>();n.forEach(v->list.add(canonical(v)));return list;}return n;}
 void move(ControlStore.Row row,ExecutionState state,Actor actor,Map<String,Object> details){store.transition(row,state);history.audit(actor,"remediation.control."+state.name().toLowerCase(Locale.ROOT),"execution_request",row.id(),row.incidentId(),Map.of("state",row.state()),Map.of("state",state),details);history.timeline(row.incidentId(),actor,"remediation.control."+state.name().toLowerCase(Locale.ROOT),null,null,row.incidentId(),details);metrics.counter("platform.remediation.control","state",state.name()).increment();}
 @Transactional(readOnly=true) public Map<String,Object> review(UUID approvalId){
  var row=store.byApproval(approvalId);if(row==null)return Map.of("mode","SIMULATED");
  Map<String,Object> out=new LinkedHashMap<>();out.put("mode","REAL_KUBERNETES_EXECUTION");out.put("control",row);out.put("criteria",criteria());
  var plan=plans.findById(row.planId()).orElseThrow();out.put("source",source(plan));out.put("confidenceApplicable",source(plan)==RemediationPolicyEngine.Source.AI);
  var evidence=store.jdbc.queryForList("select confidence_score,supporting_evidence::text as supporting_evidence from rca_reports where incident_id=? order by generated_at desc limit 1",row.incidentId());
  if(source(plan)==RemediationPolicyEngine.Source.AI&&!evidence.isEmpty()){out.put("confidence",evidence.get(0).get("confidence_score"));out.put("supportingEvidence",evidence.get(0).get("supporting_evidence"));}
  var approval=approvals.findById(approvalId).orElseThrow();out.put("approval",new com.incidentresolution.approval.dto.ApprovalResponse(approval.getId(),approval.getIncidentId(),approval.getRemediationPlanId(),approval.getStatus(),approval.getRequestedBy(),approval.getApproverUserId(),approval.getComments(),approval.getRequestedAt(),approval.getResolvedAt(),approval.getWorkflowSnapshot()));out.put("riskLevel",plan.getRiskLevel());out.put("planVersion",plan.getVersion());out.put("dispatchRequested",row.dispatchRequestedAt()!=null);
  boolean approved=approval.getStatus()==ApprovalRequest.Status.APPROVED&&approval.getApproverUserId()!=null&&row.bindingHash().equals(approval.getWorkflowSnapshot().path("bindingHash").asText());
  out.put("approvalRecorded",approved);out.put("approvalExpired",!row.approvalExpiresAt().isAfter(Instant.now()));out.put("renewalRequired",row.bindingVersion()<2||!row.approvalExpiresAt().isAfter(Instant.now()));
  try{
   var incident=store.jdbc.queryForObject("select id from incidents where id=?",UUID.class,row.incidentId());var entity=storeIncident(incident);
   var current=checkBinding(row,entity,plan,false);out.put("bindingMatches",true);out.put("currentSnapshot",current);
   var approvalPolicy=evaluate(entity,plan,command(plan.getId()),current,approved,false);var executionPolicy=evaluate(entity,plan,command(plan.getId()),current,approved,true);
   out.put("approvalPolicy",approvalPolicy);out.put("executionPolicy",executionPolicy);out.put("approvalAllowed",approvalPolicy.decision()!=RemediationPolicyEngine.Decision.DENY&&row.bindingVersion()>=2&&row.approvalExpiresAt().isAfter(Instant.now()));
   boolean monitoringReady=false;try{out.put("monitoringBaseline",requireMonitoring(entity));monitoringReady=true;}catch(ControlFailure failure){out.put("monitoringFailure",failure.getMessage());}out.put("monitoringReady",monitoringReady);
   boolean ready=monitoringReady&&approved&&row.state()==ExecutionState.APPROVED&&row.bindingVersion()>=2&&row.approvalExpiresAt().isAfter(Instant.now())&&executionPolicy.decision()==RemediationPolicyEngine.Decision.ALLOW&&row.dispatchRequestedAt()==null;
   out.put("executionReady",ready);out.put("readiness",approved?ready?"READY_FOR_EXPLICIT_DISPATCH":"APPROVED_EXECUTION_BLOCKED":"AWAITING_APPROVAL");
  }catch(ControlFailure failure){out.put("bindingMatches",false);out.put("bindingFailure",failure.getMessage());out.put("approvalAllowed",false);out.put("executionReady",false);out.put("readiness","REVALIDATION_REQUIRED");}
  out.put("enabled",settings.isEnabled()&&!store.stopped());out.put("rollback",row.command().path("action").asText().equals("SCALE_DEPLOYMENT")?"Restore captured replicas only if workload revision is unchanged; verify rollback with Prometheus":"Not applicable to pod restart; escalate failure");return out;
 }
 @Transactional(readOnly=true) public List<ControlStore.Row> list(UUID incident){return store.incident(incident);}
 public Map<String,Object> status(){return Map.of("provider",settings.getProvider(),"configurationEnabled",settings.isEnabled(),"emergencyStop",store.stopped(),"realExecutionEnabled",configuredReal()&&settings.isEnabled()&&!store.stopped(),"productionEnabled",false);}
 @Transactional public Map<String,Object> emergencyStop(boolean stopped,Actor actor){if(!stopped&&(!settings.isEnabled()||!configuredReal()))throw new ControlFailure("EXPLICIT_KUBERNETES_CONFIGURATION_REQUIRED");store.jdbc.update("update remediation_control set emergency_stop=?,updated_at=now() where singleton=true",stopped);history.audit(actor,"remediation.emergency_stop","remediation_control",null,null,null,Map.of("stopped",stopped),Map.of());return status();}
 public RemediationPolicyEngine.Source source(RemediationPlan plan){
  String source=plan.getApprovalPolicySnapshot().path("source").asText("AI");
  try{return RemediationPolicyEngine.Source.valueOf(source);}catch(Exception e){throw new ControlFailure("INVALID_PLAN_SOURCE");}
 }
 public boolean operatorPlan(RemediationPlan plan){return source(plan)==RemediationPolicyEngine.Source.OPERATOR_INITIATED_LOCAL_TEST;}
 private Incident storeIncident(UUID id){return incidentRepository.findById(id).orElseThrow();}
 @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.incident.repository.IncidentRepository incidentRepository;
 private static String key(Incident i,Command c){return "docker-desktop:"+c.namespace()+":"+c.deployment();}
}
