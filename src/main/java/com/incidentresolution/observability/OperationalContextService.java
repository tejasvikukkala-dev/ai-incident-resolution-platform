package com.incidentresolution.observability;
import com.incidentresolution.incident.dto.IncidentResponse;import java.time.*;import java.util.*;
import org.springframework.beans.factory.annotation.Value;import org.springframework.stereotype.Service;
@Service
public class OperationalContextService {
 private final OperationalEvidenceProvider provider;private final DeploymentService deployments;private final int lookback;private final boolean enabled;
 public OperationalContextService(OperationalEvidenceProvider p,DeploymentService d,@Value("${app.observability.deployment-lookback-minutes:30}") int l,@Value("${app.observability.evidence-enabled:false}") boolean enabled){provider=p;deployments=d;lookback=l;this.enabled=enabled;}
 public Map<String,Object> context(IncidentResponse i){Instant end=Instant.now();return Map.of("operationalEvidence",enabled?provider.collect(i.service().name(),i.environment(),end.minusSeconds(30),end):List.of(),"monitoringStatus",enabled?"QUERIED":"NOT_CONFIGURED","recentDeploymentChanges",deployments.recent(i.service().id(),i.environment(),i.detectedAt(),Math.max(1,Math.min(lookback,1440))),"dependencies",deployments.dependencies(i.service().id()));}
}
