package com.incidentresolution.observability;
import org.springframework.stereotype.Component;import org.springframework.scheduling.annotation.Scheduled;import org.springframework.jdbc.core.JdbcTemplate;import com.incidentresolution.remediationexecution.service.RemediationExecutionService;import java.util.UUID;
@Component public class VerificationJobRunner {
 private final JdbcTemplate jdbc;private final RemediationExecutionService service;
 public VerificationJobRunner(JdbcTemplate j,RemediationExecutionService s){jdbc=j;service=s;}
 @Scheduled(fixedDelay=2000) public void run(){for(UUID id:jdbc.queryForList("select execution_id from verification_jobs where status='PENDING' and due_at<=now() order by due_at limit 5",UUID.class))service.finishPendingVerification(id);}
}
