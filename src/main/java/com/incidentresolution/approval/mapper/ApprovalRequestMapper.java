package com.incidentresolution.approval.mapper;

import com.incidentresolution.approval.entity.ApprovalRequest;
import com.incidentresolution.approval.dto.ApprovalSummary;
import org.springframework.stereotype.Component;

@Component
public class ApprovalRequestMapper {
    public ApprovalSummary toSummary(ApprovalRequest entity) {
        return entity == null ? null : new ApprovalSummary(entity.getId(), entity.getRemediationPlanId(), entity.getIncidentId(), entity.getStatus());
    }
}
