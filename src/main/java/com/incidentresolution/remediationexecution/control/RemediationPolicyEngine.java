package com.incidentresolution.remediationexecution.control;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import com.incidentresolution.remediationexecution.control.RemediationProvider.*;
@Component
public class RemediationPolicyEngine {
 public enum Source { AI, OPERATOR_INITIATED_LOCAL_TEST }
 public enum Decision { ALLOW,REQUIRE_APPROVAL,DENY }
 public record Input(String environment,String service,String risk,Double confidence,String incidentStatus,
                     Command command,Snapshot snapshot,int attempts,Instant lastAttempt,boolean approved,boolean emergencyStop,Source source,boolean operatorAuthorized) {
  public Input(String environment,String service,String risk,Double confidence,String incidentStatus,Command command,Snapshot snapshot,int attempts,Instant lastAttempt,boolean approved,boolean emergencyStop){this(environment,service,risk,confidence,incidentStatus,command,snapshot,attempts,lastAttempt,approved,emergencyStop,Source.AI,false);}
 }
 public record Result(Decision decision,List<String> reasons,Source source) {
  public Result(Decision decision,List<String> reasons){this(decision,reasons,Source.AI);}
 }
 private final RemediationSettings settings;
 public RemediationPolicyEngine(RemediationSettings settings){this.settings=settings;}
 public Result evaluate(Input i){return evaluate(i,true);}
 public Result evaluateApproval(Input i){return evaluate(i,false);}
 private Result evaluate(Input i,boolean execution){
  List<String> reasons=new ArrayList<>();
  if(execution&&(!settings.isEnabled()||i.emergencyStop()))reasons.add("KILL_SWITCH_DISABLED");
  if(!Set.of("local","dev","stage").contains(String.valueOf(i.environment()).toLowerCase(Locale.ROOT)))reasons.add("ENVIRONMENT_DISABLED");
  if(!Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(String.valueOf(i.risk())))reasons.add("INVALID_RISK");
  if(i.source()==null)reasons.add("INVALID_SOURCE");
  if(i.source()==Source.OPERATOR_INITIATED_LOCAL_TEST){
   if(!i.operatorAuthorized())reasons.add("OPERATOR_TEST_NOT_AUTHORIZED");
   if(!"local".equals(i.environment()))reasons.add("OPERATOR_TEST_LOCAL_ONLY");
   var c=i.command();var s=i.snapshot();
   if(c==null||c.action()!=com.incidentresolution.remediation.entity.RemediationStep.ActionType.SCALE_DEPLOYMENT||!"incident-demo".equals(c.namespace())||!"demo-service".equals(c.deployment())||!Integer.valueOf(2).equals(c.replicas())||s==null||s.replicas()!=1)reasons.add("OPERATOR_TEST_TARGET_OR_SCALE_MISMATCH");
   if(s==null||!"docker-desktop".equals(s.context())||!settings.getEndpoint().equals(s.endpoint())||!RestrictedKubernetesClient.IDENTITY.equals(s.identity()))reasons.add("OPERATOR_TEST_IDENTITY_OR_CONTEXT_MISMATCH");
  }else if(i.confidence()==null||!Double.isFinite(i.confidence())||i.confidence()<0.5||i.confidence()>1)reasons.add("INSUFFICIENT_AI_CONFIDENCE");
  if(!Set.of("ROOT_CAUSE_IDENTIFIED","AWAITING_APPROVAL").contains(String.valueOf(i.incidentStatus())))reasons.add("INVALID_INCIDENT_STATE");
  try{validateTarget(i.command());}catch(ControlFailure e){reasons.add(e.getMessage());}
  if(!settings.getAllowedServices().contains(i.service()))reasons.add("SERVICE_NOT_ALLOWLISTED");
  if(i.snapshot()==null)reasons.add("SNAPSHOT_REQUIRED");
  else if(i.command()!=null&&i.command().action()==com.incidentresolution.remediation.entity.RemediationStep.ActionType.SCALE_DEPLOYMENT){
   int current=i.snapshot().replicas();Integer desired=i.command().replicas();
   if(desired==null||desired<settings.getMinReplicas()||desired>settings.getMaxReplicas()||current<settings.getMinReplicas()||current>settings.getMaxReplicas())reasons.add("REPLICA_BOUNDS");
   else if(desired==current||Math.abs(desired-current)>settings.getMaxScaleDelta())reasons.add("SCALE_DELTA");
  }
  if(i.attempts()>=settings.getMaxAttempts())reasons.add("MAX_ATTEMPTS");
  if(i.lastAttempt()!=null&&i.lastAttempt().plusSeconds(settings.getCooldownSeconds()).isAfter(Instant.now()))reasons.add("COOLDOWN");
  if(!reasons.isEmpty())return new Result(Decision.DENY,List.copyOf(reasons),i.source());
  return i.approved()?new Result(Decision.ALLOW,List.of("MATCHING_HUMAN_APPROVAL_REQUIRED_AT_EXECUTION"),i.source()):new Result(Decision.REQUIRE_APPROVAL,List.of("REAL_ACTION_REQUIRES_EXPLICIT_HUMAN_APPROVAL"),i.source());
 }
 public void validateTarget(Command c){
  if(c==null||!Set.of(com.incidentresolution.remediation.entity.RemediationStep.ActionType.SCALE_DEPLOYMENT,com.incidentresolution.remediation.entity.RemediationStep.ActionType.RESTART_POD).contains(c.action()==null?com.incidentresolution.remediation.entity.RemediationStep.ActionType.NO_ACTION:c.action()))throw new ControlFailure("ACTION_NOT_EXECUTABLE");
  if(!settings.getAllowedNamespaces().contains(c.namespace()))throw new ControlFailure("NAMESPACE_NOT_ALLOWLISTED");
  if(!settings.getAllowedDeployments().contains(c.deployment()))throw new ControlFailure("WORKLOAD_NOT_ALLOWLISTED");
  for(String value:List.of(c.namespace(),c.deployment()))if(!value.matches("[a-z0-9]([a-z0-9.-]{0,251}[a-z0-9])?"))throw new ControlFailure("INVALID_TARGET");
  if(c.action()==com.incidentresolution.remediation.entity.RemediationStep.ActionType.RESTART_POD&&(c.pod()==null||!c.pod().matches("[a-z0-9][a-z0-9.-]{0,252}")))throw new ControlFailure("INVALID_POD");
 }
}
