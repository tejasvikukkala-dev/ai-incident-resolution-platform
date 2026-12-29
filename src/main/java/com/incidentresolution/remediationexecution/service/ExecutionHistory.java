package com.incidentresolution.remediationexecution.service;

import com.incidentresolution.remediationexecution.dto.ExecutionResponse;
import java.util.List;
import java.util.UUID;

/** Read-only view for assembling diagnostic evidence. */
public interface ExecutionHistory {
    List<ExecutionResponse> list(UUID incidentId);
}
