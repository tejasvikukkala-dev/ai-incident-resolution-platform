package com.incidentresolution.remediationexecution.control;
import org.springframework.stereotype.Component;
/** Existing DryRunRemediationExecutor remains the simulated workflow implementation. */
@Component
public class SimulatedRemediationProvider implements RemediationProvider {
 public java.util.Map<String,Object> simulate(java.util.List<com.incidentresolution.remediation.entity.RemediationStep> steps){return java.util.Map.of("simulated",true,"steps",steps.stream().map(step -> java.util.Map.of("actionType",step.getActionType(),"target",step.getTarget(),"result","SIMULATED_SUCCESS")).toList());}
 public boolean real(){return false;}
 public Snapshot snapshot(Command c){throw new ControlFailure("SIMULATED_PROVIDER_HAS_NO_KUBERNETES_STATE");}
 public Snapshot execute(Command c,Snapshot before,Runnable guard){guard.run();return before;}
 public Snapshot rollback(Command c,Snapshot before,Snapshot after,Runnable guard){guard.run();return before;}
}
