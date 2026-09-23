package com.incidentresolution.remediation.service;

import com.incidentresolution.remediation.entity.RemediationStep.ActionType;
import com.incidentresolution.common.error.DomainException;
import java.util.*;
import org.springframework.stereotype.Component;

/** Allowlisted structured parameters only. Nothing here is an executable command. */
@Component
public class SafeActionPolicy {
    private static final Map<ActionType,Set<String>> KEYS=Map.of(
        ActionType.RESTART_POD,Set.of("namespace","pod"),
        ActionType.SCALE_DEPLOYMENT,Set.of("namespace","deployment","replicas"),
        ActionType.ROLLBACK_DEPLOYMENT,Set.of("namespace","deployment","revision"),
        ActionType.RESTART_SERVICE,Set.of("service"),
        ActionType.CLEAR_CACHE,Set.of("cache"),
        ActionType.RESTART_CONSUMER,Set.of("consumer"),
        ActionType.NO_ACTION,Set.of());
    public void validate(ActionType type,Map<String,String> parameters) {
        if (type==null || parameters==null || !KEYS.get(type).equals(parameters.keySet()))
            throw DomainException.invalid("Parameters must match the predefined fields for "+type);
        for (var entry:parameters.entrySet()) {
            if (entry.getValue()==null || !entry.getValue().matches("[A-Za-z0-9._:/-]{1,200}"))
                throw DomainException.invalid("Invalid action parameter: "+entry.getKey());
            if (entry.getKey().equals("replicas") || entry.getKey().equals("revision")) {
                try { int value=Integer.parseInt(entry.getValue()); if (value<1 || value>100) throw new NumberFormatException(); }
                catch (NumberFormatException exception) { throw DomainException.invalid(entry.getKey()+" must be between 1 and 100"); }
            }
        }
    }
}
