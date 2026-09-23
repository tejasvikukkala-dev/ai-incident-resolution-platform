package com.incidentresolution.ai.model;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
public record AiContext(UUID incidentId, UUID correlationId, JsonNode currentIncidentEvidence,
                        JsonNode historicalIncidentContext, Map<String,String> evidenceCatalog) {
    @com.fasterxml.jackson.annotation.JsonProperty("evidenceManifest")
    public List<MetricEvidence> evidenceManifest(){return com.incidentresolution.ai.service.EvidenceManifest.build(currentIncidentEvidence);}
}
