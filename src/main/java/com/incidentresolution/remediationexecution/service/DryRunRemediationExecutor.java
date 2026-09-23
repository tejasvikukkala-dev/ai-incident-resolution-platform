package com.incidentresolution.remediationexecution.service;

import com.incidentresolution.remediation.entity.RemediationStep;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Simulation only. Deliberately has no shell, SSH, Kubernetes, or process-launching dependency. */
@Component
public class DryRunRemediationExecutor implements RemediationExecutor {
    public Map<String,Object> execute(List<RemediationStep> steps) {
        return new com.incidentresolution.remediationexecution.control.SimulatedRemediationProvider().simulate(steps);
    }
}
