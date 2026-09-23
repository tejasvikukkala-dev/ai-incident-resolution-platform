package com.incidentresolution.remediationexecution.service;

import java.util.UUID;
import java.util.Map;

public interface VerificationService {
    Result verify(UUID incidentId,UUID executionId);
    record Result(boolean passed,Map<String,Object> details) {}
}
