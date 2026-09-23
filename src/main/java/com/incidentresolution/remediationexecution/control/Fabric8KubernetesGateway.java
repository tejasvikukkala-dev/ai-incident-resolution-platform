package com.incidentresolution.remediationexecution.control;
import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.api.model.apps.*;
import io.fabric8.kubernetes.client.KubernetesClientException;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Component;
@Component
public class Fabric8KubernetesGateway implements KubernetesGateway {
 private final RestrictedKubernetesClient credentials;
 public Fabric8KubernetesGateway(RestrictedKubernetesClient credentials){this.credentials=credentials;}
 private <T>T call(Function<io.fabric8.kubernetes.client.KubernetesClient,T> operation){
  try(var client=credentials.open()){return operation.apply(client);}catch(ControlFailure e){throw e;}catch(KubernetesClientException e){throw new ControlFailure(e.getCode()==403?"KUBERNETES_PERMISSION_DENIED":e.getCode()==409?"KUBERNETES_STATE_CHANGED":"KUBERNETES_REQUEST_FAILED");}catch(Exception e){throw new ControlFailure("KUBERNETES_UNAVAILABLE");}
 }
 public Deployment deployment(String ns,String name){return call(c->c.apps().deployments().inNamespace(ns).withName(name).get());}
 public ReplicaSet replicaSet(String ns,String name){return call(c->c.apps().replicaSets().inNamespace(ns).withName(name).get());}
 public List<Pod> pods(String ns){return call(c->c.pods().inNamespace(ns).list().getItems());}
 public void scale(String ns,String name,String uid,String rv,int replicas){call(c->{
  var operation=c.apps().deployments().inNamespace(ns).withName(name);var scale=operation.scale();
  if(!uid.equals(scale.getMetadata().getUid())||!rv.equals(scale.getMetadata().getResourceVersion()))throw new ControlFailure("KUBERNETES_STATE_CHANGED");
  scale.getSpec().setReplicas(replicas);operation.scale(scale);return null;
 });}
 public void deletePod(String ns,String name,String uid,String rv){call(c->{
  var operation=c.pods().inNamespace(ns).withName(name);var pod=operation.get();
  if(pod==null||!uid.equals(pod.getMetadata().getUid())||!rv.equals(pod.getMetadata().getResourceVersion()))throw new ControlFailure("KUBERNETES_STATE_CHANGED");
  // Fabric8 sends DeleteOptions.preconditions.resourceVersion. A recreated pod has a different version.
  operation.lockResourceVersion(rv).delete();return null;
 });}
}
