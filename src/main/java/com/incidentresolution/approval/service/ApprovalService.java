package com.incidentresolution.approval.service;

import com.incidentresolution.approval.dto.*;
import com.incidentresolution.common.model.Actor;
import java.util.UUID;
import org.springframework.data.domain.*;

public interface ApprovalService {
    Page<ApprovalResponse> pending(Pageable page);
    ApprovalResponse renew(UUID id,ApprovalDecision request,Actor actor);
    ApprovalResponse decide(UUID id,boolean approved,ApprovalDecision request,Actor actor);
}
