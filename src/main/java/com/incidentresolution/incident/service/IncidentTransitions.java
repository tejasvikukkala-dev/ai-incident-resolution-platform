package com.incidentresolution.incident.service;

import com.incidentresolution.incident.entity.Incident.Status;
import com.incidentresolution.common.error.DomainException;
import java.util.Map;
import java.util.Set;
import static com.incidentresolution.incident.entity.Incident.Status.*;

public final class IncidentTransitions {
    private IncidentTransitions() {}
    private static final Map<Status,Set<Status>> ALLOWED=Map.of(
        OPEN,Set.of(INVESTIGATING,AI_ANALYZING,FAILED,CLOSED),
        INVESTIGATING,Set.of(AI_ANALYZING,FAILED,CLOSED),
        AI_ANALYZING,Set.of(ROOT_CAUSE_IDENTIFIED,FAILED),
        ROOT_CAUSE_IDENTIFIED,Set.of(AI_ANALYZING,AWAITING_APPROVAL,FAILED),
        AWAITING_APPROVAL,Set.of(REMEDIATING,ROOT_CAUSE_IDENTIFIED,FAILED),
        REMEDIATING,Set.of(VERIFYING,FAILED),
        VERIFYING,Set.of(RESOLVED,FAILED),
        RESOLVED,Set.of(CLOSED),
        FAILED,Set.of(INVESTIGATING,CLOSED),
        CLOSED,Set.of());
    public static void validate(Status from,Status to) {
        if (!ALLOWED.getOrDefault(from,Set.of()).contains(to)) throw DomainException.conflict("Invalid incident transition: "+from+" -> "+to);
    }
    public static void validateManual(Status from,Status to) {
        validate(from,to);
        if (!(to==INVESTIGATING || to==CLOSED || (to==FAILED && (from==OPEN || from==INVESTIGATING))))
            throw DomainException.conflict("This transition is managed by analysis, approval, execution or verification");
    }
}
