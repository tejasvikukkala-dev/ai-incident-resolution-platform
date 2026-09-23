package com.incidentresolution.remediationexecution.control;
import io.fabric8.kubernetes.api.model.*;
import io.fabric8.kubernetes.api.model.apps.*;
import java.util.List;
/** Small API boundary: no generic resource mutation, exec, or credential access. */
public interface KubernetesGateway {
 Deployment deployment(String namespace,String name);
 ReplicaSet replicaSet(String namespace,String name);
 List<Pod> pods(String namespace);
 void scale(String namespace,String name,String uid,String resourceVersion,int replicas);
 void deletePod(String namespace,String name,String uid,String resourceVersion);
}
