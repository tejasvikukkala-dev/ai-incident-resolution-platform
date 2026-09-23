package com.incidentresolution.remediationexecution.control;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.util.*;
import com.incidentresolution.remediationexecution.control.RemediationProvider.*;
import com.incidentresolution.remediationexecution.service.VerificationService;
import static com.incidentresolution.remediation.entity.RemediationStep.ActionType.*;
class RemediationSafetyTest {
 RemediationSettings settings;RemediationPolicyEngine policy;
 Command command=new Command(SCALE_DEPLOYMENT,"incident-demo","demo-service",null,2);
 Snapshot snapshot=new Snapshot("docker-desktop","https://127.0.0.1:50540",RestrictedKubernetesClient.IDENTITY,"incident-demo","demo-service","uid","12",1,1,1,List.of(),Instant.now());
 @BeforeEach void setup(){settings=new RemediationSettings();settings.setProvider("kubernetes");settings.setEnabled(true);policy=new RemediationPolicyEngine(settings);}
 RemediationPolicyEngine.Result decide(String env,Double confidence,boolean approved,boolean stop,int attempts,Instant last,Command c){return policy.evaluate(new RemediationPolicyEngine.Input(env,"demo-service","HIGH",confidence,"AWAITING_APPROVAL",c,snapshot,attempts,last,approved,stop));}
 @Test void defaultsRemainSimulatedAndDisabled(){var s=new RemediationSettings();assertThat(s.getProvider()).isEqualTo("simulated");assertThat(s.isEnabled()).isFalse();}
 @Test void highConfidenceDoesNotAuthorize(){assertThat(decide("local",.95,false,false,0,null,command).decision()).isEqualTo(RemediationPolicyEngine.Decision.REQUIRE_APPROVAL);}
 @Test void approvedValidRequestMayProceed(){assertThat(decide("local",.9,true,false,0,null,command).decision()).isEqualTo(RemediationPolicyEngine.Decision.ALLOW);}
 @ParameterizedTest @ValueSource(strings={"prod","production","unknown",""}) void environmentsFailClosed(String env){assertThat(decide(env,.9,true,false,0,null,command).reasons()).contains("ENVIRONMENT_DISABLED");}
 @ParameterizedTest @ValueSource(doubles={-.1,.49,1.01,Double.NaN,Double.POSITIVE_INFINITY}) void confidenceFailClosed(double value){assertThat(decide("local",value,true,false,0,null,command).reasons()).contains("INSUFFICIENT_AI_CONFIDENCE");}
 @Test void missingConfidenceDenied(){assertThat(decide("local",null,true,false,0,null,command).decision()).isEqualTo(RemediationPolicyEngine.Decision.DENY);}
 @Test void emergencyStopWins(){assertThat(decide("local",.9,true,true,0,null,command).reasons()).contains("KILL_SWITCH_DISABLED");settings.setEnabled(false);assertThat(decide("local",.9,true,false,0,null,command).reasons()).contains("KILL_SWITCH_DISABLED");}
 @Test void namespaceAndWorkloadDenied(){assertThat(decide("local",.9,true,false,0,null,new Command(SCALE_DEPLOYMENT,"default","demo-service",null,2)).reasons()).contains("NAMESPACE_NOT_ALLOWLISTED");assertThat(decide("local",.9,true,false,0,null,new Command(SCALE_DEPLOYMENT,"incident-demo","payments",null,2)).reasons()).contains("WORKLOAD_NOT_ALLOWLISTED");}
 @ParameterizedTest @ValueSource(ints={0,1,4,6}) void replicaBoundsAndDelta(int count){assertThat(decide("local",.9,true,false,0,null,new Command(SCALE_DEPLOYMENT,"incident-demo","demo-service",null,count)).decision()).isEqualTo(RemediationPolicyEngine.Decision.DENY);}
 @Test void unsupportedActionsDenied(){assertThat(decide("local",.9,true,false,0,null,new Command(RESTART_SERVICE,"incident-demo","demo-service",null,null)).reasons()).contains("ACTION_NOT_EXECUTABLE");}
 @Test void attemptAndCooldownLimits(){assertThat(decide("local",.9,true,false,3,null,command).reasons()).contains("MAX_ATTEMPTS");assertThat(decide("local",.9,true,false,0,Instant.now(),command).reasons()).contains("COOLDOWN");}
 @Test void nullCommandRejected(){assertThat(decide("local",.9,true,false,0,null,null).decision()).isEqualTo(RemediationPolicyEngine.Decision.DENY);}
 @Test void realVerificationNeverAcceptsSimulationOrMissingData(){assertThat(ControlledExecutionWorker.realPass(new VerificationService.Result(true,Map.of("provider","simulated","simulated",true,"decision","PASSED")))).isFalse();assertThat(ControlledExecutionWorker.realPass(new VerificationService.Result(false,Map.of("provider","prometheus","simulated",false,"decision","INSUFFICIENT_DATA")))).isFalse();assertThat(ControlledExecutionWorker.realPass(new VerificationService.Result(true,Map.of("provider","prometheus","simulated",false,"decision","PASSED")))).isTrue();}
 @Test void executionStateCannotSkipApprovalOrVerification(){assertThatThrownBy(()->ExecutionState.REQUESTED.requireNext(ExecutionState.EXECUTING)).isInstanceOf(ControlFailure.class);assertThatThrownBy(()->ExecutionState.EXECUTING.requireNext(ExecutionState.SUCCEEDED)).isInstanceOf(ControlFailure.class);assertThatThrownBy(()->ExecutionState.ROLLED_BACK.requireNext(ExecutionState.EXECUTING)).isInstanceOf(ControlFailure.class);ExecutionState.VERIFYING.requireNext(ExecutionState.ROLLING_BACK);}
 @Test void staleRevisionRejected(){var changed=new Snapshot(snapshot.context(),snapshot.endpoint(),snapshot.identity(),snapshot.namespace(),snapshot.deployment(),snapshot.uid(),"13",2,1,1,List.of(),Instant.now());assertThatThrownBy(()->KubernetesRemediationProvider.sameRevision(snapshot,changed)).hasMessage("STALE_WORKLOAD_APPROVAL");}

 RemediationPolicyEngine.Result operator(boolean registered,boolean approved,String env,Command c){return policy.evaluate(new RemediationPolicyEngine.Input(env,"demo-service","MEDIUM",null,"AWAITING_APPROVAL",c,snapshot,0,null,approved,false,RemediationPolicyEngine.Source.OPERATOR_INITIATED_LOCAL_TEST,registered));}
 @Test void registeredOperatorStillRequiresHumanApproval(){assertThat(operator(true,false,"local",command).decision()).isEqualTo(RemediationPolicyEngine.Decision.REQUIRE_APPROVAL);}
 @Test void operatorLabelAloneCannotExemptConfidence(){assertThat(operator(false,true,"local",command).reasons()).contains("OPERATOR_TEST_NOT_AUTHORIZED");}
 @Test void disabledOperatorNeverAllowed(){settings.setEnabled(false);assertThat(operator(true,true,"local",command).reasons()).containsExactly("KILL_SWITCH_DISABLED");}
 @Test void operatorCannotTargetOtherEnvironmentOrWorkload(){assertThat(operator(true,true,"dev",command).reasons()).contains("OPERATOR_TEST_LOCAL_ONLY");assertThat(operator(true,true,"local",new Command(SCALE_DEPLOYMENT,"default","other",null,2)).reasons()).contains("OPERATOR_TEST_TARGET_OR_SCALE_MISMATCH","NAMESPACE_NOT_ALLOWLISTED");}
 @Test void operatorCannotChangeReplicaTestOrBounds(){settings.setMaxReplicas(1);assertThat(operator(true,true,"local",command).reasons()).contains("REPLICA_BOUNDS");assertThat(operator(true,true,"local",new Command(SCALE_DEPLOYMENT,"incident-demo","demo-service",null,3)).reasons()).contains("OPERATOR_TEST_TARGET_OR_SCALE_MISMATCH");}
 @Test void operatorMustUseRestrictedIdentity(){snapshot=new Snapshot(snapshot.context(),snapshot.endpoint(),"kubernetes-admin",snapshot.namespace(),snapshot.deployment(),snapshot.uid(),"12",1,1,1,List.of(),Instant.now());assertThat(operator(true,true,"local",command).reasons()).contains("OPERATOR_TEST_IDENTITY_OR_CONTEXT_MISMATCH");}
}
