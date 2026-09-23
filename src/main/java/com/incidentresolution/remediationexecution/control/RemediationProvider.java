package com.incidentresolution.remediationexecution.control;
import java.time.Instant;
import java.util.*;
import com.incidentresolution.remediation.entity.RemediationStep.ActionType;
public interface RemediationProvider {
    record Command(ActionType action,String namespace,String deployment,String pod,Integer replicas) {}
    record PodState(String name,String uid,String replicaSet,String replicaSetUid,boolean ready) {}
    record Snapshot(String context,String endpoint,String identity,String namespace,String deployment,String uid,
                    String resourceVersion,long generation,int replicas,int availableReplicas,List<PodState> pods,Instant capturedAt) {}
    Snapshot snapshot(Command command);
    Snapshot execute(Command command,Snapshot before,Runnable safetyCheck);
    Snapshot rollback(Command command,Snapshot before,Snapshot after,Runnable safetyCheck);
    boolean real();
}
