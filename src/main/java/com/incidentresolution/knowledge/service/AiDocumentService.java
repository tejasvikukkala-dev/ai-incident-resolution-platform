package com.incidentresolution.knowledge.service;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.service.RagService;
import com.incidentresolution.incident.service.IncidentService;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.audit.service.HistoryService;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
@Service
public class AiDocumentService {
    private final AIProvider provider;private final RagService rag;private final IncidentService incidents;private final JdbcTemplate jdbc;private final ObjectMapper json;private final EmbeddingStore embeddings;private final HistoryService history;private final TransactionTemplate tx;
    public AiDocumentService(AIProvider provider,RagService rag,IncidentService incidents,JdbcTemplate jdbc,ObjectMapper json,EmbeddingStore embeddings,HistoryService history,PlatformTransactionManager manager){this.provider=provider;this.rag=rag;this.incidents=incidents;this.jdbc=jdbc;this.json=json;this.embeddings=embeddings;this.history=history;this.tx=new TransactionTemplate(manager);}
    public JsonNode generate(UUID id,String kind,Actor actor) {
        requireResolved(id);var context=rag.build(id);var content=kind.equals("RUNBOOK")?provider.generateRunbook(context):provider.generatePostmortem(context);UUID document=UUID.randomUUID();
        return tx.execute(status->{
            requireResolved(id);
            jdbc.update("insert into ai_documents(id,incident_id,kind,status,content,evidence_context,provider,model,created_by) values(?,?,?,'DRAFT',cast(? as jsonb),cast(? as jsonb),?,?,?)",document,id,kind,content.toString(),json.valueToTree(context).toString(),provider.provider(),provider.model(),actor.name());
            history.timeline(id,actor,kind.toLowerCase()+".generated",null,null,id,Map.of("documentId",document,"status","DRAFT"));
            history.audit(actor,kind.toLowerCase()+".generated","ai_document",document,id,null,Map.of("status","DRAFT"),Map.of("provider",provider.provider(),"model",provider.model()));
            return find(document);
        });
    }
    public List<JsonNode> list(UUID id,String kind){incidents.findById(id);return jdbc.queryForList("select row_to_json(d)::text from ai_documents d where incident_id=? and kind=? order by created_at desc",String.class,id,kind).stream().map(this::parse).toList();}
    @PreAuthorize("hasAnyRole('ADMIN','APPROVER')")
    public JsonNode approve(UUID document,Actor actor) {
        return tx.execute(status->{
            var rows=jdbc.queryForList("select * from ai_documents where id=? for update",document);
            if(rows.isEmpty())throw DomainException.notFound("Runbook");var row=rows.get(0);
            if(!"RUNBOOK".equals(row.get("kind")) || !"DRAFT".equals(row.get("status")))throw DomainException.conflict("Only a draft runbook can be approved");
            UUID id=(UUID)row.get("incident_id");
            jdbc.update("update ai_documents set status='APPROVED',approved_by=?,approved_at=now(),updated_at=now() where id=?",actor.name(),document);
            embeddings.enqueue("RUNBOOK",document,id,row.get("content").toString());
            history.timeline(id,actor,"runbook.approved","DRAFT","APPROVED",id,Map.of("documentId",document));
            history.audit(actor,"runbook.approved","ai_document",document,id,Map.of("status","DRAFT"),Map.of("status","APPROVED"),Map.of());
            return find(document);
        });
    }
    @PreAuthorize("hasAnyRole('ADMIN','APPROVER')")
    public JsonNode reject(UUID document,Actor actor,String comments) {
        return tx.execute(status->{var rows=jdbc.queryForList("select * from ai_documents where id=? for update",document);
            if(rows.isEmpty())throw DomainException.notFound("Runbook");var row=rows.get(0);
            if(!"RUNBOOK".equals(row.get("kind"))||!"DRAFT".equals(row.get("status")))throw DomainException.conflict("Only a draft runbook can be rejected");
            UUID id=(UUID)row.get("incident_id");jdbc.update("update ai_documents set status='REJECTED',rejected_by=?,rejected_at=now(),updated_at=now(),review_comments=? where id=?",actor.name(),comments,document);
            history.timeline(id,actor,"runbook.rejected","DRAFT","REJECTED",id,Map.of("documentId",document,"comments",comments));
            history.audit(actor,"runbook.rejected","ai_document",document,id,Map.of("status","DRAFT"),Map.of("status","REJECTED"),Map.of("comments",comments));return find(document);});
    }
    private void requireResolved(UUID id){if(incidents.findById(id).resolvedAt()==null)throw DomainException.conflict("Document generation requires a resolved incident");}
    private JsonNode find(UUID id){return parse(jdbc.queryForObject("select row_to_json(d)::text from ai_documents d where id=?",String.class,id));}
    private JsonNode parse(String value){try{return json.readTree(value);}catch(Exception e){throw new IllegalStateException("Invalid stored document");}}
}
