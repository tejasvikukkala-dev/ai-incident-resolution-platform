package com.incidentresolution.alert.service;

import com.incidentresolution.alert.dto.*;
import com.incidentresolution.common.model.Actor;
import java.util.UUID;

public interface AlertService {
    AlertResponse ingest(AlertRequest request, Actor actor);
    AlertResponse findById(UUID id);
}
