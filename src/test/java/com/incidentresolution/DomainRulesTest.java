package com.incidentresolution;

import com.incidentresolution.incident.service.IncidentTransitions;
import com.incidentresolution.remediation.service.SafeActionPolicy;
import com.incidentresolution.remediation.entity.RemediationStep.ActionType;
import com.incidentresolution.remediationexecution.service.*;
import com.incidentresolution.common.error.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.*;
import static com.incidentresolution.incident.entity.Incident.Status.*;
import static org.assertj.core.api.Assertions.*;

class DomainRulesTest {
    private final SafeActionPolicy policy=new SafeActionPolicy();
    @Test void lifecycleRejectsSkippingApprovalOrVerification() {
        assertThatThrownBy(() -> IncidentTransitions.validate(OPEN,RESOLVED)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> IncidentTransitions.validateManual(AWAITING_APPROVAL,REMEDIATING)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> IncidentTransitions.validateManual(VERIFYING,RESOLVED)).isInstanceOf(DomainException.class);
        IncidentTransitions.validateManual(OPEN,INVESTIGATING);
        IncidentTransitions.validate(VERIFYING,RESOLVED);
    }
    @Test void resolvedAndClosedStatesCannotBeReexecuted() {
        assertThatThrownBy(() -> IncidentTransitions.validate(RESOLVED,REMEDIATING)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> IncidentTransitions.validate(CLOSED,OPEN)).isInstanceOf(DomainException.class);
    }
    @ParameterizedTest @EnumSource(ActionType.class)
    void arbitraryCommandParametersAreRejected(ActionType type) {
        assertThatThrownBy(() -> policy.validate(type,Map.of("command","rm -rf /"))).isInstanceOf(DomainException.class);
    }
    @Test void identifiersAndScalingAreBounded() {
        assertThatThrownBy(() -> policy.validate(ActionType.RESTART_SERVICE,Map.of("service","a; curl example.com"))).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> policy.validate(ActionType.SCALE_DEPLOYMENT,Map.of("namespace","dev","deployment","api","replicas","0"))).isInstanceOf(DomainException.class);
        policy.validate(ActionType.NO_ACTION,Map.of());
        policy.validate(ActionType.SCALE_DEPLOYMENT,Map.of("namespace","dev","deployment","api","replicas","2"));
    }
    @Test void executorAndVerificationAreExplicitlySimulated() {
        assertThat(new DryRunRemediationExecutor().execute(List.of())).containsEntry("simulated",true);
        var result=new SimulatedVerificationService().verify(UUID.randomUUID(),UUID.randomUUID());
        assertThat(result.passed()).isTrue();assertThat(result.details()).containsEntry("simulated",true);
    }
}
