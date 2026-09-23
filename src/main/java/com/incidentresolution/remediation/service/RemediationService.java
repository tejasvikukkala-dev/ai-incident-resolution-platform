package com.incidentresolution.remediation.service;

import com.incidentresolution.remediation.dto.*;
import com.incidentresolution.common.model.Actor;
import java.util.*;

public interface RemediationService {
    RemediationResponse propose(UUID incidentId,RemediationRequest request,Actor actor);
    List<RemediationResponse> list(UUID incidentId);
}
