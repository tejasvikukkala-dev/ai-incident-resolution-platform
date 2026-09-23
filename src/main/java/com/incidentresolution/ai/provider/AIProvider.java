package com.incidentresolution.ai.provider;
import com.incidentresolution.ai.model.*;
import com.fasterxml.jackson.databind.JsonNode;
/** Advisory only: implementations cannot execute actions or bypass approval. */
public interface AIProvider {
    String provider();
    String model();
    RcaResult analyzeIncident(AiContext context);
    String summarizeIncident(AiContext context);
    RcaResult recommendRemediation(AiContext context);
    JsonNode generateRunbook(AiContext context);
    JsonNode generatePostmortem(AiContext context);
}
