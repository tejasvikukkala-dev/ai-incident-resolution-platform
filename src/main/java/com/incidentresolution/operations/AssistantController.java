package com.incidentresolution.operations;
import com.incidentresolution.ai.service.RagService;
import com.incidentresolution.knowledge.service.KnowledgeService;
import com.incidentresolution.analysis.service.AnalysisService;
import com.incidentresolution.incident.service.IncidentService;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
/** Retrieval-grounded, read-only assistant. It has no executor or remediation-service dependency. */
@RestController @RequestMapping("/api/v1/assistant")
public class AssistantController {
    private final RagService rag;private final KnowledgeService knowledge;private final AnalysisService analysis;private final IncidentService incidents;
    public AssistantController(RagService rag,KnowledgeService knowledge,AnalysisService analysis,IncidentService incidents){this.rag=rag;this.knowledge=knowledge;this.analysis=analysis;this.incidents=incidents;}
    public record Query(@NotBlank @Size(max=1000) String question,UUID incidentId){}
    @PostMapping("/query") public Map<String,Object> query(@Valid @RequestBody Query request){
        if(request.incidentId()==null){var matches=knowledge.similar(null,request.question());return Map.of("answer",matches.isEmpty()?"No matching incident history was found. Select an incident for current evidence.":"These historical incidents may be relevant. Historical similarity does not establish the cause of a current incident.","evidence",List.of(),"relatedIncidents",matches,"confidence",0,"mode","RETRIEVAL_ONLY");}
        var id=request.incidentId();var incident=incidents.findById(id);var context=rag.build(id);
        var report=analysis.list(id).stream().filter(j->j.report()!=null).findFirst().map(j->j.report()).orElse(null);
        String q=request.question().toLowerCase(Locale.ROOT);String answer;
        if(q.contains("chang"))answer="The evidence includes the stored incident timeline below. No deployment or configuration change feed is integrated, so a preceding infrastructure change cannot be established.";
        else if(q.contains("similar")||q.contains("before")||q.contains("previous"))answer="Historical incidents and their recorded resolutions are shown below. Simulation flags remain authoritative; previous resolutions are not proof of this incident's cause.";
        else if(report==null)answer="No completed RCA is available for "+incident.incidentNumber()+". Review its linked alerts and run AI analysis. No monitoring evidence beyond stored alerts has been inspected.";
        else if(q.contains("check"))answer="Suggested additional evidence: "+(report.structuredResult()==null?"Review linked alerts and collect missing monitoring data":report.structuredResult().path("additionalDataRequired"))+". Recommendations remain advisory and require human review.";
        else answer=report.summary()+" Probable cause (hypothesis): "+report.probableRootCause()+". This answer is grounded in the stored RCA; it is not a new diagnosis.";
        return Map.of("answer",answer,"evidence",context.currentIncidentEvidence(),"relatedIncidents",context.historicalIncidentContext().path("similarIncidents"),"confidence",report==null||report.confidenceScore()==null?0:report.confidenceScore(),"mode","RETRIEVAL_ONLY");
    }
}
