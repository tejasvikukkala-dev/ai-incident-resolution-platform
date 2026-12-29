package com.incidentresolution.remediationexecution.service;

import java.util.*;

public interface RemediationExecutionService extends ExecutionHistory {
    void execute(UUID eventId,UUID incidentId,UUID planId,UUID approvalId);
    void finishPendingVerification(UUID executionId);
}
