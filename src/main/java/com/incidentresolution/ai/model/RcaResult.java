package com.incidentresolution.ai.model;
import java.math.BigDecimal;
import java.util.*;
import com.incidentresolution.remediation.entity.RemediationStep.ActionType;
public record RcaResult(String incidentSummary, String probableRootCause, BigDecimal confidenceScore,
    List<String> supportingEvidence, List<Action> recommendedActions, String riskAssessment,
    String reasoningSummary, List<String> additionalDataRequired, List<EvidenceAssessment> evidenceAssessment) {
    public record EvidenceAssessment(String metric, Boolean supplied, BigDecimal observedValue, String interpretation) {}
    public record Action(ActionType actionType, Map<String,String> parameters, String reason) {}
    public String confidenceLevel() {
        return confidenceScore.compareTo(new BigDecimal("0.80"))>=0?"HIGH":confidenceScore.compareTo(new BigDecimal("0.50"))>=0?"MEDIUM":"LOW";
    }
}
