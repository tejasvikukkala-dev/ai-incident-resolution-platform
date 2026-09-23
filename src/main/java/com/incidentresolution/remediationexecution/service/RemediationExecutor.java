package com.incidentresolution.remediationexecution.service;

import com.incidentresolution.remediation.entity.RemediationStep;
import java.util.List;
import java.util.Map;

public interface RemediationExecutor {
    Map<String,Object> execute(List<RemediationStep> steps);
}
