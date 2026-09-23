package com.incidentresolution.analysis.service;

import com.incidentresolution.analysis.dto.AnalysisResponse;
import com.incidentresolution.common.model.Actor;
import java.util.*;

public interface AnalysisService {
    AnalysisResponse request(UUID incidentId,Actor actor);
    List<AnalysisResponse> list(UUID incidentId);
    void complete(UUID eventId,UUID incidentId,UUID jobId);
}
