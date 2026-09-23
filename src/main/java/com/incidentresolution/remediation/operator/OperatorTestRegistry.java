package com.incidentresolution.remediation.operator;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.remediation.entity.RemediationPlan;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
@Component
public class OperatorTestRegistry {
 public static final String SOURCE="OPERATOR_INITIATED_LOCAL_TEST";
 private final JdbcTemplate jdbc;
 public OperatorTestRegistry(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public void requirePreparation(Incident incident,Actor actor){
  if(actor.userId()==null||!actor.userId().equals(incident.getCreatedBy())||!SOURCE.equals(incident.getSource())||!"local".equals(incident.getEnvironment())||incident.getStatus()!=Incident.Status.AWAITING_APPROVAL)
   throw DomainException.conflict("Operator test requires a fresh registered local test incident");
  if(jdbc.queryForObject("select count(*) from operator_local_tests where incident_id=? and initiated_by=? and plan_id is null",Integer.class,incident.getId(),actor.userId())!=1||hasAnalysis(incident.getId()))
   throw DomainException.conflict("Operator test origin is not authorized");
 }
 public void bind(UUID incident,UUID plan){if(jdbc.update("update operator_local_tests set plan_id=? where incident_id=? and plan_id is null",plan,incident)!=1)throw DomainException.conflict("Operator test is already bound");}
 public boolean authorized(Incident i,RemediationPlan p){
  return SOURCE.equals(i.getSource())&&SOURCE.equals(p.getApprovalPolicySnapshot().path("source").asText())&&"local".equals(i.getEnvironment())&&i.getCreatedBy()!=null&&i.getCreatedBy().equals(p.getCreatedBy())&&!hasAnalysis(i.getId())&&
   jdbc.queryForObject("select count(*) from operator_local_tests where incident_id=? and plan_id=? and initiated_by=?",Integer.class,i.getId(),p.getId(),i.getCreatedBy())==1;
 }
 public Map<String,Object> binding(UUID plan){return jdbc.queryForMap("select request_id,incident_id,plan_id,initiated_by,reason from operator_local_tests where plan_id=?",plan);}
 private boolean hasAnalysis(UUID id){return jdbc.queryForObject("select (select count(*) from analysis_jobs where incident_id=?)+(select count(*) from rca_reports where incident_id=?)",Integer.class,id,id)>0;}
}
