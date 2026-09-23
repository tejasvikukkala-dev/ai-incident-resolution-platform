package com.incidentresolution.remediationexecution.service;

import java.util.UUID;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Explicit local development provider; never used as an outage fallback. */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.verification.provider",havingValue="simulated",matchIfMissing=true)
public class SimulatedVerificationService implements VerificationProvider {
    public Result verify(UUID incidentId,UUID executionId) {
        return new Result(true,Map.of("simulated",true,"message","MVP verification passed; no monitoring system was queried"));
    }
}
