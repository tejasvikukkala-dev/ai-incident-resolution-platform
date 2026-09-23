package com.incidentresolution.ai.service;
import java.time.*;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class AiTelemetry {
    private final JdbcTemplate jdbc;
    public AiTelemetry(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void record(UUID incident,String provider,String model,String capability,OffsetDateTime start,
                       boolean success,String error,Integer inputTokens,Integer outputTokens) {
        var end=OffsetDateTime.now();
        jdbc.update("insert into ai_requests(id,incident_id,correlation_id,provider,model,capability,requested_at,responded_at,latency_ms,success,error_code,input_tokens,output_tokens) values(?,?,?,?,?,?,?,?,?,?,?,?,?)",
            UUID.randomUUID(),incident,incident,provider,model,capability,start,end,Duration.between(start,end).toMillis(),success,error,inputTokens,outputTokens);
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void grounding(UUID incident,String model,int attempt,String status,String manifest,String raw,String violations){
        jdbc.update("insert into ai_grounding_attempts(id,incident_id,correlation_id,provider,model,attempt_number,status,evidence_manifest,raw_model_result,violations) values(?,?,?,?,?,?,?,?::jsonb,?,?::jsonb)",
            UUID.randomUUID(),incident,incident,"ollama",model,attempt,status,manifest,raw,violations);
    }
}
