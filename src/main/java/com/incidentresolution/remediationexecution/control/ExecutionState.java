package com.incidentresolution.remediationexecution.control;
import java.util.*;
public enum ExecutionState {
 REQUESTED,POLICY_CHECKED,AWAITING_APPROVAL,APPROVED,EXECUTING,VERIFYING,SUCCEEDED,FAILED,ROLLING_BACK,ROLLED_BACK,ROLLBACK_FAILED,DENIED;
 public void requireNext(ExecutionState next){
  Set<ExecutionState> allowed=switch(this){
   case REQUESTED -> Set.of(POLICY_CHECKED,DENIED);
   case POLICY_CHECKED -> Set.of(AWAITING_APPROVAL,DENIED);
   case AWAITING_APPROVAL -> Set.of(APPROVED,DENIED);
   case APPROVED -> Set.of(AWAITING_APPROVAL,EXECUTING,DENIED,FAILED);
   case EXECUTING -> Set.of(VERIFYING,ROLLING_BACK,FAILED);
   case VERIFYING -> Set.of(SUCCEEDED,ROLLING_BACK,FAILED);
   case ROLLING_BACK -> Set.of(ROLLED_BACK,ROLLBACK_FAILED);
   default -> Set.of();
  };
  if(!allowed.contains(next))throw new ControlFailure("INVALID_EXECUTION_TRANSITION");
 }
}
