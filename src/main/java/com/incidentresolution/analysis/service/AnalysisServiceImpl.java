package com.incidentresolution.analysis.service;
import com.incidentresolution.analysis.dto.*;
import com.incidentresolution.analysis.entity.*;
import com.incidentresolution.analysis.repository.*;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.model.*;
import com.incidentresolution.ai.service.*;
import com.incidentresolution.knowledge.service.EmbeddingStore;
import com.incidentresolution.incident.service.*;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.inbox.EventInbox;
import com.incidentresolution.messaging.event.Events;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
@Service
public class AnalysisServiceImpl implements AnalysisService {
    private final AnalysisJobRepository jobs;private final RcaReportRepository reports;private final IncidentService incidents;
    private final IncidentWorkflow workflow;private final AIProvider provider;private final RagService rag;private final RcaValidator validator;
    private final HistoryService history;private final EventPublisher events;private final EventInbox inbox;private final ObjectMapper json;private final EmbeddingStore embeddings;
    private final TransactionTemplate tx;private final EvidenceSanitizer sanitizer;
    public AnalysisServiceImpl(AnalysisJobRepository jobs,RcaReportRepository reports,IncidentService incidents,IncidentWorkflow workflow,AIProvider provider,RagService rag,RcaValidator validator,HistoryService history,EventPublisher events,EventInbox inbox,ObjectMapper json,EmbeddingStore embeddings,PlatformTransactionManager manager,EvidenceSanitizer sanitizer) {
        this.jobs=jobs;this.reports=reports;this.incidents=incidents;this.workflow=workflow;this.provider=provider;this.rag=rag;this.validator=validator;
        this.history=history;this.events=events;this.inbox=inbox;this.json=json;this.embeddings=embeddings;this.tx=new TransactionTemplate(manager);this.sanitizer=sanitizer;
    }
    @Transactional public AnalysisResponse request(UUID id,Actor actor) {
        var incident=workflow.lock(id);if("OPERATOR_INITIATED_LOCAL_TEST".equals(incident.getSource()))throw DomainException.conflict("Operator subsystem tests cannot be reclassified as AI incidents");workflow.transition(incident,Incident.Status.AI_ANALYZING,actor,"AI analysis requested");
        history.timeline(id,actor,"analysis.requested",null,null,id,Map.of("provider",provider.provider()));
        var context=new AnalysisContext(1,OffsetDateTime.now(),incidents.findById(id));
        var job=new AnalysisJob();job.setIncidentId(id);job.setCreatedBy(actor.userId());job.setParameters(sanitizer.clean(context));jobs.saveAndFlush(job);
        history.audit(actor,"analysis.requested","analysis_job",job.getId(),id,null,Map.of("status","PENDING"),Map.of("provider",provider.provider()));
        events.publish(id,id,new Events.AnalysisRequested(id,job.getId()));return response(job);
    }
    @Transactional(readOnly=true) public List<AnalysisResponse> list(UUID id){incidents.findById(id);return jobs.findByIncidentIdOrderByCreatedAtDesc(id).stream().map(this::response).toList();}
    // Never hold incident locks or a database transaction while waiting on an AI provider.
    // RUNNING jobs are replayable after a crash; the inbox receipt commits only with the final outcome.
    public void complete(UUID eventId,UUID id,UUID jobId) {
        AnalysisContext snapshot=tx.execute(status->{
            var incident=workflow.lock(id);var job=jobs.findById(jobId).orElseThrow(()->DomainException.notFound("Analysis job"));
            if(!id.equals(job.getIncidentId()))throw DomainException.invalid("Analysis job does not belong to incident");
            if(job.getStatus()==AnalysisJob.Status.SUCCEEDED || job.getStatus()==AnalysisJob.Status.FAILED)return null;
            if(incident.getStatus()!=Incident.Status.AI_ANALYZING)throw DomainException.conflict("Incident is not awaiting analysis");
            job.setStatus(AnalysisJob.Status.RUNNING);job.setStartedAt(OffsetDateTime.now());
            return json.convertValue(job.getParameters(),AnalysisContext.class);
        });
        if(snapshot==null)return;
        AiContext context;RcaResult result;
        try {context=rag.build(snapshot);result=provider.analyzeIncident(context);result=validator.parse(json.valueToTree(result).toString(),context);}
        catch(AiUnavailableException | IllegalArgumentException exception) {
            String cause=exception instanceof AiUnavailableException ? ((AiUnavailableException)exception).getReason() : exception instanceof RcaValidator.InvalidRcaException ? exception.getMessage() : "AI_INVALID_RESPONSE";
            boolean groundingFailed="GROUNDING_FAILED".equals(cause);
            String failureCode=groundingFailed?"GROUNDING_FAILED":"AI_ANALYSIS_FAILED";
            tx.executeWithoutResult(status->{
                var incident=workflow.lock(id);var job=jobs.findById(jobId).orElseThrow();
                if(job.getStatus()!=AnalysisJob.Status.RUNNING || !inbox.firstDelivery("analysis-v1",eventId))return;
                job.setStatus(AnalysisJob.Status.FAILED);job.setCompletedAt(OffsetDateTime.now());
                job.setLogs(json.valueToTree(Map.of("error",failureCode,"cause",cause,"retryable",!groundingFailed,"recovery","Check Ollama/model, move incident to INVESTIGATING, and request analysis again")));
                var actor=Actor.system("ai-analysis");workflow.transition(incident,Incident.Status.FAILED,actor,"AI analysis failed; incident evidence retained");
                history.timeline(id,actor,"analysis.failed",null,null,id,Map.of("jobId",jobId,"error",failureCode));
                history.audit(actor,"analysis.failed","analysis_job",jobId,id,Map.of("status","RUNNING"),Map.of("status","FAILED"),Map.of("retryable",!groundingFailed,"cause",cause));
            });return;
        }
        final var output=result;final var evidence=context;
        tx.executeWithoutResult(status->{
            var incident=workflow.lock(id);var job=jobs.findById(jobId).orElseThrow();
            if(job.getStatus()!=AnalysisJob.Status.RUNNING || !inbox.firstDelivery("analysis-v1",eventId))return;
            var report=new RcaReport();report.setIncidentId(id);report.setAnalysisJobId(jobId);report.setSummary(output.incidentSummary());report.setProbableRootCause(output.probableRootCause());report.setConfidenceScore(output.confidenceScore());
            report.setSupportingEvidence(json.valueToTree(output.supportingEvidence()));report.setRecommendedActions(json.valueToTree(output.recommendedActions()));report.setAiProvider(provider.provider());report.setAiModel(provider.model());
            report.setStructuredResult(json.valueToTree(output));report.setEvidenceContext(json.valueToTree(evidence));reports.saveAndFlush(report);
            job.setStatus(AnalysisJob.Status.SUCCEEDED);job.setCompletedAt(OffsetDateTime.now());job.setLogs(json.valueToTree(Map.of("confidenceLevel",output.confidenceLevel(),"humanReviewRequired",true)));
            var actor=Actor.system("ai-analysis");workflow.transition(incident,Incident.Status.ROOT_CAUSE_IDENTIFIED,actor,"Advisory RCA generated; human review required");
            history.timeline(id,actor,"analysis.completed",null,null,id,Map.of("jobId",jobId,"reportId",report.getId(),"confidence",output.confidenceScore()));
            history.audit(actor,"analysis.completed","analysis_job",jobId,id,Map.of("status","RUNNING"),Map.of("status","SUCCEEDED"),Map.of("provider",provider.provider(),"model",provider.model()));
            embeddings.enqueue("RCA",report.getId(),id,output.incidentSummary()+" "+output.probableRootCause());
            events.publish(id,id,new Events.AnalysisCompleted(id,jobId,report.getId()));
        });
    }
    private AnalysisResponse response(AnalysisJob job) {
        var report=reports.findByAnalysisJobId(job.getId()).map(r->new AnalysisResponse.Report(r.getId(),r.getSummary(),r.getProbableRootCause(),r.getConfidenceScore(),r.getSupportingEvidence(),r.getRecommendedActions(),r.getAiProvider(),r.getAiModel(),r.getStructuredResult(),r.getEvidenceContext())).orElse(null);
        return new AnalysisResponse(job.getId(),job.getIncidentId(),job.getStatus(),job.getParameters(),report,job.getLogs());
    }
}
