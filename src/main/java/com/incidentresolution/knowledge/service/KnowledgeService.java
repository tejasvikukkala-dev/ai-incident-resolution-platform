package com.incidentresolution.knowledge.service;
import java.util.*;
import com.fasterxml.jackson.databind.JsonNode;
public interface KnowledgeService {
    void capture(UUID eventId,UUID incidentId);
    void reindex(UUID incidentId,com.incidentresolution.common.model.Actor actor);
    JsonNode get(UUID incidentId);
    List<Map<String,Object>> similar(UUID incidentId,String query);
}
