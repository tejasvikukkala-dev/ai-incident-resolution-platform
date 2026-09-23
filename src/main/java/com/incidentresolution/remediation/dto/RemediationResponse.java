package com.incidentresolution.remediation.dto;

import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.approval.entity.ApprovalRequest;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

public record RemediationResponse(UUID id,UUID incidentId,String title,String description,
    RemediationPlan.RiskLevel riskLevel,boolean requiresApproval,RemediationPlan.Status status,
    String expectedResult,UUID approvalId,ApprovalRequest.Status approvalStatus,List<Step> steps,String source) {
    public record Step(UUID id,int stepOrder,RemediationStep.ActionType actionType,String target,
                       JsonNode parameters,JsonNode rollbackInformation,Integer timeoutSeconds) {}
}
