package com.incidentresolution.knowledge.controller;
import com.incidentresolution.knowledge.service.*;
import com.incidentresolution.ai.service.RagService;
import com.incidentresolution.ai.provider.AIProvider;
import com.incidentresolution.ai.model.RcaResult;
import com.incidentresolution.common.security.ActorResolver;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import io.swagger.v3.oas.annotations.Operation;
@RestController @RequestMapping("/api/v1")
public class KnowledgeController {
    private final KnowledgeService knowledge;private final RagService rag;private final AiDocumentService documents;private final ActorResolver actors;private final AIProvider ai;
    public KnowledgeController(KnowledgeService knowledge,RagService rag,AiDocumentService documents,ActorResolver actors,AIProvider ai){this.knowledge=knowledge;this.rag=rag;this.documents=documents;this.actors=actors;this.ai=ai;}
    @GetMapping("/incidents/{id}/similar") @Operation(summary="Find semantically similar resolved incidents",description="Similarity is supporting context, not causal proof; simulated resolutions are labeled.")
    public List<Map<String,Object>> similar(@PathVariable UUID id){return knowledge.similar(id,rag.searchable(id));}
    @GetMapping("/incidents/{id}/knowledge") public JsonNode knowledge(@PathVariable UUID id){return knowledge.get(id);}
    @PostMapping("/incidents/{id}/knowledge/reindex") @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String,String> reindex(@PathVariable UUID id){knowledge.reindex(id,actors.current());return Map.of("status","QUEUED");}
    @PostMapping("/incidents/{id}/runbooks") @ResponseStatus(HttpStatus.CREATED) @Operation(summary="Generate a draft runbook; does not authorize execution")
    public JsonNode runbook(@PathVariable UUID id){return documents.generate(id,"RUNBOOK",actors.current());}
    @GetMapping("/incidents/{id}/runbooks") public List<JsonNode> runbooks(@PathVariable UUID id){return documents.list(id,"RUNBOOK");}
    @PostMapping("/runbooks/{id}/approve") public JsonNode approve(@PathVariable UUID id){return documents.approve(id,actors.current());}
    public record Review(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=2000) String comments){}
    @PostMapping("/runbooks/{id}/reject") public JsonNode reject(@PathVariable UUID id,@jakarta.validation.Valid @RequestBody Review review){return documents.reject(id,actors.current(),review.comments());}
    @PostMapping("/incidents/{id}/postmortem") @ResponseStatus(HttpStatus.CREATED)
    public JsonNode postmortem(@PathVariable UUID id){return documents.generate(id,"POSTMORTEM",actors.current());}
    @GetMapping("/incidents/{id}/postmortem") public List<JsonNode> postmortems(@PathVariable UUID id){return documents.list(id,"POSTMORTEM");}
    @PostMapping("/incidents/{id}/recommendations") @Operation(summary="Generate advisory safe-action recommendations; never creates or executes a plan")
    public RcaResult recommend(@PathVariable UUID id){return ai.recommendRemediation(rag.build(id));}
    @PostMapping("/incidents/{id}/summary") public Map<String,String> summary(@PathVariable UUID id){return Map.of("summary",ai.summarizeIncident(rag.build(id)));}
}
