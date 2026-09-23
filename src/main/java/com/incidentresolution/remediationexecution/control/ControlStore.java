package com.incidentresolution.remediationexecution.control;
import com.fasterxml.jackson.databind.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
@Component
public class ControlStore {
 final JdbcTemplate jdbc;final ObjectMapper json;
 public ControlStore(JdbcTemplate jdbc,ObjectMapper json){this.jdbc=jdbc;this.json=json;}
 public record Row(UUID id,UUID planId,UUID incidentId,UUID approvalId,UUID executionId,UUID idempotencyKey,ExecutionState state,String environment,String workloadKey,JsonNode command,JsonNode approvedSnapshot,JsonNode preSnapshot,JsonNode postSnapshot,String bindingHash,Instant approvalExpiresAt,Instant operationStartedAt,Instant dueAt,Instant rollbackStartedAt,Instant rollbackDueAt,JsonNode verification,JsonNode rollbackResult,JsonNode policy,String failureCode,boolean releaseSafe,int bindingVersion,Integer boundPlanVersion,Instant dispatchRequestedAt,UUID dispatchRequestedBy){
  @com.fasterxml.jackson.annotation.JsonProperty("source") public String source(){return policy.path("source").asText("AI");}
 }
 public Row get(UUID id){return jdbc.queryForObject("select * from controlled_remediations where id=?",this::map,id);}
 public Row byPlan(UUID plan){var rows=jdbc.query("select * from controlled_remediations where plan_id=?",this::map,plan);return rows.isEmpty()?null:rows.get(0);}
 public Row byApproval(UUID approval){var rows=jdbc.query("select * from controlled_remediations where approval_id=?",this::map,approval);return rows.isEmpty()?null:rows.get(0);}
 public List<Row> incident(UUID incident){return jdbc.query("select * from controlled_remediations where incident_id=? order by created_at",this::map,incident);}
 public void transition(Row row,ExecutionState next){row.state().requireNext(next);if(jdbc.update("update controlled_remediations set state=?,updated_at=now() where id=? and state=?",next.name(),row.id(),row.state().name())!=1)throw new ControlFailure("CONCURRENT_EXECUTION_STATE_CHANGE");}
 public boolean stopped(){return !Boolean.FALSE.equals(jdbc.queryForObject("select emergency_stop from remediation_control where singleton=true",Boolean.class));}
 public String write(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new ControlFailure("CONTROL_SERIALIZATION_FAILED");}}
 public <T>T read(JsonNode value,Class<T> type){try{return json.treeToValue(value,type);}catch(Exception e){throw new ControlFailure("CONTROL_STATE_INVALID");}}
 private JsonNode node(ResultSet r,String key)throws SQLException{try{String value=r.getString(key);return value==null?json.nullNode():json.readTree(value);}catch(Exception e){throw new SQLException("Invalid control state");}}
 private Instant instant(ResultSet r,String key)throws SQLException{var t=r.getTimestamp(key);return t==null?null:t.toInstant();}
 private Row map(ResultSet r,int n)throws SQLException{return new Row(r.getObject("id",UUID.class),r.getObject("plan_id",UUID.class),r.getObject("incident_id",UUID.class),r.getObject("approval_id",UUID.class),r.getObject("execution_id",UUID.class),r.getObject("idempotency_key",UUID.class),ExecutionState.valueOf(r.getString("state")),r.getString("environment"),r.getString("workload_key"),node(r,"command"),node(r,"approved_snapshot"),node(r,"pre_snapshot"),node(r,"post_snapshot"),r.getString("binding_hash"),instant(r,"approval_expires_at"),instant(r,"operation_started_at"),instant(r,"due_at"),instant(r,"rollback_started_at"),instant(r,"rollback_due_at"),node(r,"verification"),node(r,"rollback_result"),node(r,"policy"),r.getString("failure_code"),r.getBoolean("release_safe"),r.getInt("binding_version"),(Integer)r.getObject("bound_plan_version"),instant(r,"dispatch_requested_at"),r.getObject("dispatch_requested_by",UUID.class));}
}
