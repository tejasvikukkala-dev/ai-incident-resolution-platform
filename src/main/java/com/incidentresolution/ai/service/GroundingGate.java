package com.incidentresolution.ai.service;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.incidentresolution.common.error.DomainException;
/** Independent server-side gate; changing incident state cannot authorize a failed RCA. */
@Component
public class GroundingGate {
    private final JdbcTemplate jdbc;
    public GroundingGate(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void require(UUID incident){
        var latest=jdbc.queryForList("select status from ai_grounding_attempts where incident_id=? order by created_at desc limit 1",String.class,incident);
        var jobs=jdbc.queryForList("select coalesce(logs->>'cause','') from analysis_jobs where incident_id=? order by created_at desc limit 1",String.class,incident);
        if(!latest.isEmpty()&&"GROUNDING_FAILED".equals(latest.get(0))||!jobs.isEmpty()&&"GROUNDING_FAILED".equals(jobs.get(0)))
            throw DomainException.conflict("GROUNDING_FAILED: a new grounded analysis is required before remediation or approval");
    }
}
