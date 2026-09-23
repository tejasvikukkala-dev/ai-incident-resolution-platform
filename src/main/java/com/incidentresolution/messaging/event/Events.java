package com.incidentresolution.messaging.event;

import java.util.UUID;
import com.incidentresolution.incident.entity.Incident;

public final class Events {
    private Events() {}
    public interface Payload { String eventType(); }
    public record AlertIngested(UUID alertId) implements Payload { public String eventType() { return "alert.ingested"; } }
    public record IncidentCreated(UUID incidentId, String incidentNumber) implements Payload { public String eventType() { return "incident.created"; } }
    public record IncidentUpdated(UUID incidentId, Incident.Status status, String reason) implements Payload { public String eventType() { return "incident.updated"; } }
    public record AnalysisRequested(UUID incidentId, UUID analysisJobId) implements Payload { public String eventType() { return "incident.analysis.requested"; } }
    public record AnalysisCompleted(UUID incidentId, UUID analysisJobId, UUID reportId) implements Payload { public String eventType() { return "incident.analysis.completed"; } }
    public record RemediationRequested(UUID incidentId, UUID planId, UUID approvalId) implements Payload { public String eventType() { return "remediation.requested"; } }
    public record RemediationApproved(UUID incidentId, UUID planId, UUID approvalId) implements Payload { public String eventType() { return "remediation.approved"; } }
    public record RemediationRejected(UUID incidentId, UUID planId, UUID approvalId) implements Payload { public String eventType() { return "remediation.rejected"; } }
    public record RemediationExecuted(UUID incidentId, UUID planId, UUID executionId) implements Payload { public String eventType() { return "remediation.executed"; } }
    public record RemediationFailed(UUID incidentId, UUID planId, UUID executionId, String reason) implements Payload { public String eventType() { return "remediation.failed"; } }
    public record IncidentResolved(UUID incidentId, UUID executionId) implements Payload { public String eventType() { return "incident.resolved"; } }
}
