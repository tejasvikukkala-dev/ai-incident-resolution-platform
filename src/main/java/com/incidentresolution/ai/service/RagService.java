package com.incidentresolution.ai.service;
import com.incidentresolution.ai.model.AiContext;
import com.incidentresolution.analysis.dto.AnalysisContext;
import com.incidentresolution.incident.service.IncidentService;
import com.incidentresolution.remediation.service.RemediationService;
import com.incidentresolution.remediationexecution.service.ExecutionHistory;
import com.incidentresolution.knowledge.service.KnowledgeService;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
@Service
public class RagService {
    @org.springframework.beans.factory.annotation.Autowired(required=false) private com.incidentresolution.observability.OperationalContextService operational;
    private final IncidentService incidents;private final KnowledgeService knowledge;private final RemediationService remediation;private final ExecutionHistory executions;
    private final EvidenceSanitizer sanitizer;private final ObjectMapper json;private final JdbcTemplate jdbc;
    public RagService(IncidentService incidents,KnowledgeService knowledge,RemediationService remediation,ExecutionHistory executions,EvidenceSanitizer sanitizer,ObjectMapper json,JdbcTemplate jdbc){this.incidents=incidents;this.knowledge=knowledge;this.remediation=remediation;this.executions=executions;this.sanitizer=sanitizer;this.json=json;this.jdbc=jdbc;}
    // Mapper returns chronological records. Keep the trigger and the latest observations.
    static <T> List<T> evidenceWindow(List<T> entries) {
        if (entries.size() <= 30) return entries;
        List<T> selected = new ArrayList<>(30);
        selected.add(entries.get(0));
        selected.addAll(entries.subList(entries.size() - 29, entries.size()));
        return selected;
    }

    public String searchable(UUID id){return searchable(incidents.findById(id));}
    private String searchable(com.incidentresolution.incident.dto.IncidentResponse i) {
        return i.title()+" service "+i.service().name()+" environment "+i.environment()+" severity "+i.severity()+" symptoms "+evidenceWindow(i.alerts()).stream().map(a->a.message()).toList();
    }
    public AiContext build(UUID id){return build(new AnalysisContext(1,java.time.OffsetDateTime.now(),incidents.findById(id)));}
    public AiContext build(AnalysisContext snapshot) {
        var i=snapshot.incident();UUID id=i.id();
        var current=json.createObjectNode();var incident=sanitizer.clean(i);
        ((com.fasterxml.jackson.databind.node.ObjectNode) incident).set("alerts", sanitizer.clean(evidenceWindow(i.alerts())));
        // Compact timeline detail to avoid consuming the model window with repeated audit payloads.
        var timeline=json.createArrayNode();
        evidenceWindow(i.timeline()).forEach(t->{var entry=json.createObjectNode();entry.put("id",t.id().toString());entry.put("type",t.entryType());entry.put("at",t.createdAt().toString());entry.put("from",t.previousState());entry.put("to",t.newState());timeline.add(entry);});
        ((com.fasterxml.jackson.databind.node.ObjectNode)incident).set("timeline",timeline);current.set("incident",incident);
        current.set("remediations",sanitizer.clean(remediation.list(id)));current.set("executions",sanitizer.clean(executions.list(id)));
        current.set("previousRcaReports",sanitizer.clean(jdbc.queryForList("select summary,probable_root_cause,confidence_score,ai_provider from rca_reports where incident_id=? order by generated_at desc limit 3",id)));
        if(operational!=null)current.set("operationalContext",sanitizer.clean(operational.context(i)));
        current.put("capturedAt",snapshot.capturedAt().toString());current.put("approvalRequired",true);
        var matches=knowledge.similar(id,searchable(i));
        var historical=json.createObjectNode();var compactHistory=json.createArrayNode();
        for(var match:matches){var compact=json.createObjectNode();for(String field:List.of("incident_id","incident_number","similarity_score","root_cause","resolution","simulated"))compact.set(field,sanitizer.clean(match.get(field)));
            // Preserve action outcomes without embedding entire old API responses into the prompt.
            var actions=json.createArrayNode();Object previous=match.get("successful_remediation");
            if(previous instanceof String text)try{for(var plan:json.readTree(text))for(var step:plan.path("steps")){if(actions.size()>=3)break;var action=json.createObjectNode();action.set("actionType",step.path("actionType"));action.set("target",step.path("target"));action.set("status",plan.path("status"));actions.add(sanitizer.clean(action));}}catch(Exception ignored){compact.put("remediationDetailUnavailable",true);}
            compact.set("successfulRemediation",actions);compactHistory.add(compact);
        }
        historical.set("similarIncidents",compactHistory);
        var runbooks=json.createArrayNode();
        Map<String,String> evidence=new LinkedHashMap<>();evidence.put("incident:"+id,"Current incident fields and service/environment");
        if(current.has("operationalContext")){current.path("operationalContext").path("operationalEvidence").forEach(m->{if(!m.path("value").isNull()&&m.path("value").isNumber())evidence.put("metric:"+m.path("metric").asText()+":"+id,"Measured metric; use supplied unit, window and source");});evidence.put("changes:"+id,"Recent correlated deployment changes; causality unproven");evidence.put("dependencies:"+id,"Declared immediate dependencies, not observed failures");}
        evidenceWindow(i.alerts()).forEach(a->evidence.put("alert:"+a.id(),"Supplied current alert"));
        evidenceWindow(i.timeline()).forEach(t->evidence.put("timeline:"+t.id(),"Stored current timeline event"));
        for(var match:matches) {
            evidence.put("history:"+match.get("incident_id"),"Historical similarity; not proof; simulation flag is authoritative");
            for(String content:jdbc.queryForList("select content::text from ai_documents where incident_id=? and kind='RUNBOOK' and status='APPROVED' order by approved_at desc limit 1",String.class,match.get("incident_id")))
                try{runbooks.add(sanitizer.clean(json.readTree(content)));}catch(Exception e){throw new IllegalStateException("Invalid stored runbook");}
        }
        historical.set("approvedRunbooks",runbooks);
        // Explicitly bound the supplied context; never rely on silent model context truncation.
        int omitted=0;
        while(current.toString().length()+historical.toString().length()>18000 && !runbooks.isEmpty()) {
            runbooks.remove(runbooks.size()-1);omitted++;
        }
        if(omitted>0)historical.put("omittedRunbookCount",omitted);
        if(current.toString().length()+historical.toString().length()>18000)
            throw new com.incidentresolution.ai.provider.AiUnavailableException("AI_CONTEXT_BUDGET: incident evidence exceeds the local model context budget");
        var context=new AiContext(id,id,current,historical,evidence);
        // Build/validate before the provider call; never derive current availability from RAG.
        context.evidenceManifest();
        return context;
    }
}
