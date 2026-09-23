package com.incidentresolution.analysis.dto;
import com.incidentresolution.analysis.entity.AnalysisJob;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import java.math.BigDecimal;
public record AnalysisResponse(UUID id,UUID incidentId,AnalysisJob.Status status,JsonNode context,Report report,JsonNode diagnostics) {
    public record Report(UUID id,String summary,String probableRootCause,BigDecimal confidenceScore,
        JsonNode supportingEvidence,JsonNode recommendedActions,String provider,String model,JsonNode structuredResult,JsonNode evidenceContext) {}
}
