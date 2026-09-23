package com.incidentresolution.remediationexecution.control;
import io.fabric8.kubernetes.api.model.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
import static com.incidentresolution.remediation.entity.RemediationStep.ActionType.*;
@Component
public class KubernetesRemediationProvider implements RemediationProvider {
 private final KubernetesGateway api;private final RemediationSettings settings;private final RemediationPolicyEngine policy;
 public KubernetesRemediationProvider(KubernetesGateway api,RemediationSettings settings,RemediationPolicyEngine policy){this.api=api;this.settings=settings;this.policy=policy;}
 public boolean real(){return true;}
 public Snapshot snapshot(Command command){
  policy.validateTarget(command);
  var deployment=api.deployment(command.namespace(),command.deployment());
  if(deployment==null||deployment.getSpec()==null||deployment.getMetadata().getDeletionTimestamp()!=null)throw new ControlFailure("DEPLOYMENT_UNAVAILABLE");
  var m=deployment.getMetadata();List<PodState> pods=new ArrayList<>();
  for(var p:api.pods(command.namespace())){
   var owner=owner(p.getMetadata(),"ReplicaSet");if(owner==null)continue;
   var rs=api.replicaSet(command.namespace(),owner.getName());if(rs==null||!owner.getUid().equals(rs.getMetadata().getUid()))continue;
   var parent=owner(rs.getMetadata(),"Deployment");if(parent==null||!m.getUid().equals(parent.getUid())||!command.deployment().equals(parent.getName()))continue;
   boolean ready=p.getMetadata().getDeletionTimestamp()==null&&p.getStatus()!=null&&p.getStatus().getConditions()!=null&&p.getStatus().getConditions().stream().anyMatch(c->"Ready".equals(c.getType())&&"True".equals(c.getStatus()));
   pods.add(new PodState(p.getMetadata().getName(),p.getMetadata().getUid(),owner.getName(),owner.getUid(),ready));
  }
  var status=deployment.getStatus();int available=status==null||status.getAvailableReplicas()==null?0:status.getAvailableReplicas();
  if(status==null||status.getObservedGeneration()==null||status.getObservedGeneration()<m.getGeneration())available=0;
  return new Snapshot("docker-desktop",settings.getEndpoint(),RestrictedKubernetesClient.IDENTITY,command.namespace(),command.deployment(),m.getUid(),m.getResourceVersion(),m.getGeneration(),deployment.getSpec().getReplicas(),available,List.copyOf(pods),Instant.now());
 }
 public Snapshot execute(Command command,Snapshot approved,Runnable guard){
  enabled();guard.run();Snapshot current=snapshot(command);sameRevision(approved,current);
  if(command.action()==SCALE_DEPLOYMENT){bounds(current.replicas(),command.replicas());guard.run();api.scale(command.namespace(),command.deployment(),current.uid(),current.resourceVersion(),command.replicas());}
  else {
   var expected=current.pods().stream().filter(p->p.name().equals(command.pod())).findFirst().orElseThrow(()->new ControlFailure("POD_NOT_OWNED_BY_WORKLOAD"));
   if(approved.pods().stream().noneMatch(p->p.name().equals(expected.name())&&p.uid().equals(expected.uid())))throw new ControlFailure("STALE_POD_APPROVAL");
   var pod=api.pods(command.namespace()).stream().filter(p->expected.uid().equals(p.getMetadata().getUid())).findFirst().orElseThrow(()->new ControlFailure("POD_UNAVAILABLE"));
   guard.run();api.deletePod(command.namespace(),command.pod(),expected.uid(),pod.getMetadata().getResourceVersion());
  }
  return ready(command,current,command.action()==SCALE_DEPLOYMENT?command.replicas():current.replicas(),guard);
 }
 public Snapshot rollback(Command command,Snapshot before,Snapshot after,Runnable guard){
  enabled();policy.validateTarget(command);if(command.action()!=SCALE_DEPLOYMENT)throw new ControlFailure("ROLLBACK_NOT_APPLICABLE");
  guard.run();var current=snapshot(command);sameRevision(after,current);bounds(current.replicas(),before.replicas());
  guard.run();api.scale(command.namespace(),command.deployment(),current.uid(),current.resourceVersion(),before.replicas());
  return ready(new Command(SCALE_DEPLOYMENT,command.namespace(),command.deployment(),null,before.replicas()),current,before.replicas(),guard);
 }
 private Snapshot ready(Command command,Snapshot before,int desired,Runnable guard){
  long deadline=System.nanoTime()+java.time.Duration.ofSeconds(settings.getReadinessSeconds()).toNanos();
  do{
   enabled();guard.run();var now=snapshot(command);
   if(!before.uid().equals(now.uid()))throw new ControlFailure("WORKLOAD_REPLACED");
   boolean replaced=command.action()!=RESTART_POD||(now.pods().stream().noneMatch(p->p.name().equals(command.pod()))&&now.pods().stream().anyMatch(p->p.ready()&&before.pods().stream().noneMatch(old->old.uid().equals(p.uid()))));
   if(now.replicas()==desired&&now.availableReplicas()>=desired&&now.pods().stream().filter(PodState::ready).count()>=desired&&replaced)return now;
   try{Thread.sleep(250);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new ControlFailure("READINESS_INTERRUPTED");}
  }while(System.nanoTime()<deadline);
  throw new ControlFailure("READINESS_TIMEOUT");
 }
 public static void sameRevision(Snapshot approved,Snapshot current){
  if(!approved.uid().equals(current.uid())||approved.generation()!=current.generation()||approved.replicas()!=current.replicas()||!approved.endpoint().equals(current.endpoint())||!approved.identity().equals(current.identity())||!approved.namespace().equals(current.namespace())||!approved.deployment().equals(current.deployment()))throw new ControlFailure("STALE_WORKLOAD_APPROVAL");
 }
 private void bounds(int current,Integer desired){if(desired==null||current<settings.getMinReplicas()||current>settings.getMaxReplicas()||desired<settings.getMinReplicas()||desired>settings.getMaxReplicas()||desired==current||Math.abs(current-desired)>settings.getMaxScaleDelta())throw new ControlFailure("REPLICA_BOUNDS_OR_DELTA");}
 private void enabled(){if(!settings.isEnabled()||!"kubernetes".equals(settings.getProvider()))throw new ControlFailure("REAL_REMEDIATION_DISABLED");}
 private static OwnerReference owner(ObjectMeta m,String kind){return m.getOwnerReferences()==null?null:m.getOwnerReferences().stream().filter(o->kind.equals(o.getKind())&&Boolean.TRUE.equals(o.getController())).findFirst().orElse(null);}
}
