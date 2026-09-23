package com.incidentresolution.incident.service;

import com.incidentresolution.incident.dto.*;
import com.incidentresolution.common.model.Actor;
import java.util.UUID;
import org.springframework.data.domain.*;

public interface IncidentService {
    Page<IncidentResponse> list(Pageable page);
    IncidentResponse findById(UUID id);
    IncidentResponse findByNumber(String number);
    IncidentResponse changeStatus(UUID id,IncidentRequests.StatusChange request,Actor actor);
    IncidentResponse assign(UUID id,IncidentRequests.Assignment request,Actor actor);
}
