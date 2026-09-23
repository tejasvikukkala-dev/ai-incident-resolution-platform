package com.incidentresolution.observability;
import io.micrometer.core.instrument.*;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.stereotype.Component;import org.springframework.scheduling.annotation.Scheduled;import java.util.*;import java.util.concurrent.ConcurrentHashMap;import java.util.concurrent.atomic.AtomicReference;
@Component
public class PlatformMetrics {
 private final JdbcTemplate jdbc;private final MeterRegistry registry;private final Map<String,AtomicReference<Double>> values=new ConcurrentHashMap<>();
 public PlatformMetrics(JdbcTemplate j,MeterRegistry r){jdbc=j;registry=r;}
 private void set(String name,double value,String...tags){String key=name+Arrays.toString(tags);var ref=values.computeIfAbsent(key,k->{var v=new AtomicReference<Double>(0.0);Gauge.builder(name,v,x->x.get()).tags(tags).register(registry);return v;});ref.set(value);}
 @Scheduled(fixedDelay=10000) public void refresh(){try{
  for(String status:List.of("OPEN","INVESTIGATING","AI_ANALYZING","ROOT_CAUSE_IDENTIFIED","AWAITING_APPROVAL","REMEDIATING","VERIFYING","RESOLVED","FAILED","CLOSED"))for(String severity:List.of("LOW","MEDIUM","HIGH","CRITICAL"))set("platform.incidents",jdbc.queryForObject("select count(*) from incidents where status=? and severity=?",Double.class,status,severity),"status",status,"severity",severity);
  set("platform.incidents.created",jdbc.queryForObject("select count(*) from incidents",Double.class));set("platform.incidents.resolved",jdbc.queryForObject("select count(*) from incidents where resolved_at is not null",Double.class));
  Double mttr=jdbc.queryForObject("select avg(extract(epoch from resolved_at-detected_at)) from incidents where resolved_at is not null",Double.class);set("platform.incidents.mttr.seconds",mttr==null?0:mttr);
  for(String status:List.of("PENDING","RUNNING","SUCCEEDED","FAILED"))set("platform.rca.jobs",jdbc.queryForObject("select count(*) from analysis_jobs where status=?",Double.class,status),"status",status);
  for(String status:List.of("RUNNING","SUCCEEDED","FAILED"))set("platform.remediation.executions",jdbc.queryForObject("select count(*) from execution_records where status=?",Double.class,status),"status",status);
  for(String status:List.of("NOT_STARTED","PENDING","VERIFYING","PASSED","FAILED"))set("platform.verification.results",jdbc.queryForObject("select count(*) from execution_records where verification_status=?",Double.class,status),"status",status);
  for(boolean success:List.of(true,false))set("platform.ai.requests",jdbc.queryForObject("select count(*) from ai_requests where success=?",Double.class,success),"outcome",success?"success":"failure");
  for(String bucket:List.of("HIGH","MEDIUM","LOW"))set("platform.rca.confidence",jdbc.queryForObject("select count(*) from rca_reports where (case when confidence_score>=.8 then 'HIGH' when confidence_score>=.5 then 'MEDIUM' else 'LOW' end)=?",Double.class,bucket),"band",bucket);
  set("platform.metrics.refresh.healthy",1);
 }catch(Exception unavailable){set("platform.metrics.refresh.healthy",0);}}
}
