package com.incidentresolution.knowledge.service;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.config.AiProperties;
import com.incidentresolution.ai.service.EvidenceSanitizer;
import com.incidentresolution.incident.service.IncidentService;
import com.incidentresolution.remediation.service.RemediationService;
import com.incidentresolution.remediationexecution.service.RemediationExecutionService;
import com.incidentresolution.messaging.inbox.EventInbox;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.audit.service.HistoryService;
import com.fasterxml.jackson.databind.*;
import java.time.Duration;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class KnowledgeServiceImpl implements KnowledgeService {
    private final JdbcTemplate jdbc;private final IncidentService incidents;private final RemediationService remediation;private final RemediationExecutionService executions;
    private final EventInbox inbox;private final EmbeddingStore store;private final EmbeddingProvider embeddings;private final AiProperties config;private final ObjectMapper json;private final EvidenceSanitizer sanitizer;private final HistoryService history;
    private final Map<String,float[]> queryCache=Collections.synchronizedMap(new LinkedHashMap<>(32,.75f,true){protected boolean removeEldestEntry(Map.Entry<String,float[]> e){return size()>128;}});
    public KnowledgeServiceImpl(JdbcTemplate jdbc,IncidentService incidents,RemediationService remediation,RemediationExecutionService executions,EventInbox inbox,EmbeddingStore store,EmbeddingProvider embeddings,AiProperties config,ObjectMapper json,EvidenceSanitizer sanitizer,HistoryService history){this.jdbc=jdbc;this.incidents=incidents;this.remediation=remediation;this.executions=executions;this.inbox=inbox;this.store=store;this.embeddings=embeddings;this.config=config;this.json=json;this.sanitizer=sanitizer;this.history=history;}
    @Transactional public void capture(UUID eventId,UUID id) {
        if(!inbox.firstDelivery("knowledge-v1",eventId))return;
        var incident=incidents.findById(id);
        if("OPERATOR_INITIATED_LOCAL_TEST".equals(incident.source()))return; // Subsystem tests are not causal incident knowledge.
        if(incident.resolvedAt()==null)return;
        var report=jdbc.queryForList("select summary,probable_root_cause from rca_reports where incident_id=? order by generated_at desc limit 1",id);
        String summary=report.isEmpty()?incident.title():Objects.toString(report.get(0).get("summary"),incident.title());
        String cause=report.isEmpty()?"Root cause unavailable":Objects.toString(report.get(0).get("probable_root_cause"),"Unknown");
        var plans=sanitizer.clean(remediation.list(id));var records=sanitizer.clean(executions.list(id));
        var successful=json.createArrayNode();var failed=json.createArrayNode();
        for(var execution:records) {
            var target="SUCCEEDED".equals(execution.path("status").asText())?successful:failed;
            for(var plan:plans)if(plan.path("id").asText().equals(execution.path("planId").asText()) || plan.path("id").asText().equals(execution.path("remediationPlanId").asText()))target.add(plan);
        }
        // Phase 2 execution is simulation only: never promote it as proof of an operational fix.
        boolean simulated=records.isEmpty();for(var record:records)if(record.path("logs").path("simulated").asBoolean())simulated=true;
        boolean measured=false;for(var record:records)if("prometheus".equals(record.path("verificationDetails").path("provider").asText())&&"PASSED".equals(record.path("verificationStatus").asText()))measured=true;
        String resolution=measured?"Prometheus measured recovery within the configured window. The execution record identifies whether the action was simulated or real; temporal correlation alone does not prove causation.":simulated?"Dry-run remediation and simulated verification passed; real recovery is unverified.":"Recorded verification passed.";
        String lessons="Review the evidence and obtain human approval. Historical similarity is not causal proof.";
        String searchable=com.incidentresolution.ai.service.EvidenceSanitizer.redact(incident.title()+" Service: "+incident.service().name()+" Environment: "+incident.environment()+" Symptoms: "+incident.alerts().stream().map(a->a.message()).toList()+" Root cause: "+cause+" Resolution: "+resolution+" Remediation: "+successful);
        var symptoms=sanitizer.clean(incident.alerts().stream().map(a->Map.of("id",a.id(),"message",Objects.toString(a.message(),""))).toList());
        jdbc.update("""
            insert into incident_knowledge(incident_id,incident_number,incident_summary,symptoms,root_cause,resolution,successful_remediation,failed_remediation,affected_service,environment,severity,resolution_duration_seconds,lessons_learned,searchable_text,simulated,resolved_at)
            values(?,?,?,cast(? as jsonb),?,?,cast(? as jsonb),cast(? as jsonb),?,?,?,?,?,?,?,?)
            on conflict(incident_id) do update set incident_summary=excluded.incident_summary,root_cause=excluded.root_cause,resolution=excluded.resolution,successful_remediation=excluded.successful_remediation,failed_remediation=excluded.failed_remediation,searchable_text=excluded.searchable_text,updated_at=now()
            """,id,incident.incidentNumber(),summary,symptoms.toString(),cause,resolution,successful.toString(),failed.toString(),incident.service().name(),incident.environment(),incident.severity().name(),Math.max(0,Duration.between(incident.detectedAt(),incident.resolvedAt()).toSeconds()),lessons,searchable,simulated,incident.resolvedAt());
        store.enqueue("INCIDENT",id,id,searchable);
        history.timeline(id,Actor.system("incident-memory"),"knowledge.captured",null,null,id,Map.of("simulated",simulated));
        history.audit(Actor.system("incident-memory"),"knowledge.captured","incident_knowledge",id,id,null,Map.of("captured",true),Map.of("simulated",simulated));
    }
    @Transactional public void reindex(UUID id,Actor actor) {
        var knowledge=get(id);
        store.enqueue("INCIDENT",id,id,knowledge.path("searchable_text").asText());
        for(var row:jdbc.queryForList("select id,summary,probable_root_cause from rca_reports where incident_id=?",id))
            store.enqueue("RCA",(UUID)row.get("id"),id,Objects.toString(row.get("summary"),"")+" "+Objects.toString(row.get("probable_root_cause"),""));
        for(var row:jdbc.queryForList("select id,content::text from ai_documents where incident_id=? and kind='RUNBOOK' and status='APPROVED'",id))
            store.enqueue("RUNBOOK",(UUID)row.get("id"),id,(String)row.get("content"));
        store.retryFailed(id);
        history.audit(actor,"knowledge.reindex.requested","incident_knowledge",id,id,null,Map.of("queued",true),Map.of("model",embeddings.model()));
        history.timeline(id,actor,"knowledge.reindex.requested",null,null,id,Map.of("model",embeddings.model()));
    }
    public JsonNode get(UUID id) {
        incidents.findById(id);var rows=jdbc.queryForList("select row_to_json(k)::text from incident_knowledge k where incident_id=?",String.class,id);
        if(rows.isEmpty())throw DomainException.notFound("Incident knowledge");try{return json.readTree(rows.get(0));}catch(Exception e){throw new IllegalStateException(e);}
    }
    public List<Map<String,Object>> similar(UUID id,String query) {
        query = com.incidentresolution.ai.service.EvidenceSanitizer.redact(query);
        String bounded=query.substring(0,Math.min(query.length(),3500));String key=embeddings.provider()+embeddings.model()+embeddings.dimensions()+EmbeddingStore.hash(bounded);
        float[] vector=queryCache.get(key);if(vector==null){vector=embeddings.embed(bounded,true,id);queryCache.put(key,vector);}
        return jdbc.queryForList("""
            with compatible as materialized (
                select * from knowledge_embeddings where embedding is not null and provider=? and model=? and dimensions=? and source_type in ('INCIDENT','RCA') and incident_id is distinct from cast(? as uuid)
            ), ranked as (
                select k.incident_id,k.incident_number,k.root_cause,k.resolution,k.successful_remediation::text as successful_remediation,k.resolved_at,k.simulated,
                    max(1-(e.embedding <=> cast(? as vector))) as similarity_score
                from compatible e join incident_knowledge k on k.incident_id=e.incident_id
                group by k.incident_id
            ) select * from ranked where similarity_score>=? order by similarity_score desc limit ?
            """,embeddings.provider(),embeddings.model(),embeddings.dimensions(),id,EmbeddingStore.vector(vector),config.getSimilarityThreshold(),config.getTopK());
    }
}
