package com.incidentresolution.remediation.operator;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.jdbc.core.JdbcTemplate;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
import com.incidentresolution.incident.entity.Incident;
import com.incidentresolution.incident.repository.IncidentRepository;
import com.incidentresolution.remediation.service.RemediationServiceImpl;
import com.incidentresolution.remediation.dto.*;
import com.incidentresolution.remediation.entity.*;
import com.incidentresolution.remediationexecution.control.ControlledRemediationService;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.messaging.outbox.EventPublisher;
import com.incidentresolution.messaging.event.Events;
@Service
public class OperatorLocalTestService {
 @org.springframework.beans.factory.annotation.Autowired private OperatorIdentity identity;
 private final JdbcTemplate jdbc;private final IncidentRepository incidents;private final RemediationServiceImpl remediation;private final ControlledRemediationService control;private final HistoryService history;private final EventPublisher events;
 public OperatorLocalTestService(JdbcTemplate jdbc,IncidentRepository incidents,RemediationServiceImpl remediation,ControlledRemediationService control,HistoryService history,EventPublisher events){this.jdbc=jdbc;this.incidents=incidents;this.remediation=remediation;this.control=control;this.history=history;this.events=events;}
 @Transactional @PreAuthorize("hasRole('ADMIN')")
 public RemediationResponse prepare(UUID requestId,String reason,Actor actor){
  actor=identity.require(actor);
  if(!control.configuredReal())throw DomainException.conflict("Explicit Kubernetes provider required for local test preparation");
  jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?,0))","operator-local-test:"+requestId);
  var existing=jdbc.queryForList("select incident_id,initiated_by,reason from operator_local_tests where request_id=?",requestId);
  if(!existing.isEmpty()){
   var row=existing.get(0);if(!actor.userId().equals(row.get("initiated_by"))||!reason.strip().equals(row.get("reason")))throw DomainException.conflict("Operator request id is already bound to different input");
   return remediation.list((UUID)row.get("incident_id")).stream().findFirst().orElseThrow(()->DomainException.conflict("Incomplete operator test"));
  }
  var service=jdbc.queryForList("select id from services where name='demo-service'",UUID.class);if(service.size()!=1)throw DomainException.notFound("Local demo-service registry");
  var incident=new Incident();incident.setIncidentNumber("LOCAL-TEST-"+UUID.randomUUID());incident.setTitle(OperatorTestRegistry.SOURCE+": demo-service scale 1 to 2");incident.setDescription(reason.strip());incident.setSource(OperatorTestRegistry.SOURCE);incident.setEnvironment("local");incident.setAffectedServiceId(service.get(0));incident.setSeverity(Incident.Severity.LOW);incident.setStatus(Incident.Status.AWAITING_APPROVAL);incident.setDetectedAt(OffsetDateTime.now());incident.setCreatedBy(actor.userId());incident.setCorrelationKey("operator-local-test:"+requestId);incidents.saveAndFlush(incident);
  jdbc.update("insert into operator_local_tests(request_id,incident_id,initiated_by,reason) values(?,?,?,?)",requestId,incident.getId(),actor.userId(),reason.strip());
  history.timeline(incident.getId(),actor,"operator.local_test.created",null,"AWAITING_APPROVAL",incident.getId(),Map.of("source",OperatorTestRegistry.SOURCE,"requestId",requestId,"reason",reason.strip()));
  history.audit(actor,"operator.local_test.created","incident",incident.getId(),incident.getId(),null,Map.of("status","AWAITING_APPROVAL"),Map.of("source",OperatorTestRegistry.SOURCE,"requestId",requestId));
  events.publish(incident.getId(),incident.getId(),new Events.IncidentCreated(incident.getId(),incident.getIncidentNumber()));
  var params=Map.of("namespace","incident-demo","deployment","demo-service","replicas","2");var rollback=new RemediationRequest.Rollback(RemediationStep.ActionType.SCALE_DEPLOYMENT,Map.of("namespace","incident-demo","deployment","demo-service","replicas","1"));
  var request=new RemediationRequest(OperatorTestRegistry.SOURCE+": controlled scale 1 to 2",reason.strip(),RemediationPlan.RiskLevel.MEDIUM,"Two ready replicas and all required Prometheus checks within unchanged thresholds; restore captured replica count if verification fails.",List.of(new RemediationRequest.Step(RemediationStep.ActionType.SCALE_DEPLOYMENT,"demo-service",params,rollback,60)));
  return remediation.proposeOperatorTest(incident.getId(),request,actor);
 }
}
