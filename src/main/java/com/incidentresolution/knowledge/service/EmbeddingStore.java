package com.incidentresolution.knowledge.service;
import com.incidentresolution.ai.provider.*;
import com.incidentresolution.ai.service.EvidenceSanitizer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class EmbeddingStore {
    private final JdbcTemplate jdbc;private final EmbeddingProvider provider;
    public EmbeddingStore(JdbcTemplate jdbc,EmbeddingProvider provider){this.jdbc=jdbc;this.provider=provider;}
    public static String hash(String text){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    public static String vector(float[] values){return Arrays.toString(values);}
    @Transactional(propagation=Propagation.MANDATORY)
    public void enqueue(String type,UUID source,UUID incident,String text) {
        text = EvidenceSanitizer.redact(text);
        String bounded=text.substring(0,Math.min(text.length(),3500));
        jdbc.update("""
            insert into knowledge_embeddings(source_type,source_id,incident_id,provider,model,dimensions,content_hash,searchable_text)
            values(?,?,?,?,?,?,?,?) on conflict(source_type,source_id,provider,model,dimensions) do update
            set content_hash=excluded.content_hash,searchable_text=excluded.searchable_text,embedding=null,attempts=0,error_code=null,next_attempt_at=now(),updated_at=now()
            where knowledge_embeddings.content_hash <> excluded.content_hash
            """,type,source,incident,provider.provider(),provider.model(),provider.dimensions(),hash(bounded),bounded);
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public void retryFailed(UUID incident) {
        jdbc.update("update knowledge_embeddings set attempts=0,error_code=null,next_attempt_at=now() where incident_id=? and provider=? and model=? and dimensions=? and embedding is null and error_code is not null",incident,provider.provider(),provider.model(),provider.dimensions());
    }
    @Scheduled(fixedDelayString="${app.ai.embedding-poll-ms:2000}")
    public void processPending() {
        var rows=jdbc.queryForList("select * from knowledge_embeddings where embedding is null and attempts<3 and next_attempt_at<=now() and provider=? and model=? and dimensions=? order by updated_at limit 2",provider.provider(),provider.model(),provider.dimensions());
        for(var row:rows) {
            Object[] key={row.get("source_type"),row.get("source_id"),provider.provider(),provider.model(),provider.dimensions(),row.get("content_hash")};
            if(jdbc.update("update knowledge_embeddings set attempts=attempts+1,next_attempt_at=now()+interval '5 minutes' where source_type=? and source_id=? and provider=? and model=? and dimensions=? and content_hash=? and embedding is null and next_attempt_at<=now()",key)!=1)continue;
            try {
                var value=vector(provider.embed(EvidenceSanitizer.redact((String)row.get("searchable_text")),false,(UUID)row.get("incident_id")));
                jdbc.update("update knowledge_embeddings set embedding=cast(? as vector),error_code=null,updated_at=now() where source_type=? and source_id=? and provider=? and model=? and dimensions=? and content_hash=?",value,key[0],key[1],key[2],key[3],key[4],key[5]);
            }catch(RuntimeException e){jdbc.update("update knowledge_embeddings set error_code='EMBEDDING_FAILED',next_attempt_at=now()+interval '30 seconds',updated_at=now() where source_type=? and source_id=? and provider=? and model=? and dimensions=? and content_hash=?",key);}
        }
    }
}
