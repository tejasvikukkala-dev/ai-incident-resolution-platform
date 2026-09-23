package com.incidentresolution.alert.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.alert.dto.*;
import com.incidentresolution.alert.entity.Alert;
import com.incidentresolution.alert.mapper.AlertMapper;
import com.incidentresolution.alert.repository.AlertRepository;
import com.incidentresolution.incident.entity.ManagedService;
import com.incidentresolution.incident.repository.ManagedServiceRepository;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.support.DatabaseLocks;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertServiceImpl implements AlertService {
    private final AlertRepository alerts; private final ManagedServiceRepository services;
    private final AlertMapper mapper; private final ObjectMapper json; private final DatabaseLocks locks;
    private final EventPublisher events; private final HistoryService history;
    public AlertServiceImpl(AlertRepository alerts, ManagedServiceRepository services, AlertMapper mapper,
                            ObjectMapper json, DatabaseLocks locks, EventPublisher events, HistoryService history) {
        this.alerts=alerts; this.services=services; this.mapper=mapper; this.json=json;
        this.locks=locks; this.events=events; this.history=history;
    }
    @Override @Transactional
    public AlertResponse ingest(AlertRequest request, Actor actor) {
        String source=normalize(request.source()), serviceName=normalize(request.service()), env=normalize(request.environment());
        String external=blankToNull(request.externalId());
        String key=hashParts(source, serviceName, env, request.severity().name(),
            external == null ? hashParts(request.message().strip(),request.detectedAt().toInstant().toString(),blankToNull(request.host())) : external);
        locks.acquire("alert:"+hashParts(source,external == null ? key : external));
        if (external != null && alerts.findBySourceAndExternalId(source, external).isPresent())
            throw DomainException.conflict("An alert with this source and externalId already exists");
        if (external == null && alerts.existsByDedupKeyAndCreatedAtAfter(key, OffsetDateTime.now().minusMinutes(5)))
            throw DomainException.conflict("Duplicate alert received within the deduplication window");
        if (request.rawPayload()!=null && !request.rawPayload().isObject()) throw DomainException.invalid("rawPayload must be a JSON object");
        locks.acquire("service:"+serviceName);
        ManagedService service=services.findByName(serviceName).orElseGet(() -> {
            ManagedService created=new ManagedService(); created.setName(serviceName); return services.saveAndFlush(created);
        });
        Alert alert=new Alert(); alert.setSource(source); alert.setExternalId(external); alert.setServiceId(service.getId());
        alert.setEnvironment(env); alert.setSeverity(request.severity()); alert.setMessage(request.message().strip());
        alert.setDetectedAt(request.detectedAt()); alert.setHost(blankToNull(request.host())); alert.setPod(blankToNull(request.pod()));
        alert.setCluster(blankToNull(request.cluster())); alert.setMetricName(blankToNull(request.metricName())); alert.setMetricValue(request.metricValue());
        var payload=request.rawPayload()==null ? json.createObjectNode() : (com.fasterxml.jackson.databind.node.ObjectNode)request.rawPayload().deepCopy();
        payload.putObject("_ingestion").put("errorFamily", normalizeOptional(request.errorFamily()))
            .put("correlationKey", normalizeOptional(request.correlationKey()));
        alert.setRawPayload(payload); alert.setDedupKey(key); alert.setCreatedBy(actor.userId()); alerts.saveAndFlush(alert);
        AlertResponse response=mapper.toResponse(alert);
        history.audit(actor,"alert.ingested","alert",alert.getId(),alert.getId(),null,response,Map.of("dedupKey",key));
        events.publish(alert.getId(),alert.getId(),new Events.AlertIngested(alert.getId()));
        return response;
    }
    @Override @Transactional(readOnly=true)
    public AlertResponse findById(UUID id) { return mapper.toResponse(alerts.findById(id).orElseThrow(() -> DomainException.notFound("Alert"))); }
    public static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
    private static String normalizeOptional(String value) { return value==null ? "" : normalize(value); }
    private static String blankToNull(String value) { return value==null || value.isBlank() ? null : value.strip(); }
    public static String hashParts(String... parts) {
        return hash(Arrays.stream(parts).map(value -> Objects.toString(value, "")).map(value -> value.length()+":"+value).collect(java.util.stream.Collectors.joining()));
    }
    public static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
