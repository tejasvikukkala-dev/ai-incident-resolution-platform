package com.incidentresolution.remediationexecution.service;

import java.util.*;
import com.incidentresolution.remediationexecution.dto.ExecutionResponse;

public interface RemediationExecutionService {
    void execute(UUID eventId,UUID incidentId,UUID planId,UUID approvalId);
    void finishPendingVerification(UUID executionId);
    List<ExecutionResponse> list(UUID incidentId);
}
