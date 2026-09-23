package com.incidentresolution.remediation.operator;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.auth.entity.UserAccount;
import com.incidentresolution.auth.repository.UserAccountRepository;
import com.incidentresolution.audit.service.HistoryService;
import com.incidentresolution.common.model.Actor;
import com.incidentresolution.common.error.DomainException;
/** Records an already-authenticated development principal for attribution; grants no credentials or roles. */
@Component
public class OperatorIdentity {
 private final Environment environment;private final UserAccountRepository users;private final JdbcTemplate jdbc;private final ObjectMapper json;private final HistoryService history;
 public OperatorIdentity(Environment environment,UserAccountRepository users,JdbcTemplate jdbc,ObjectMapper json,HistoryService history){this.environment=environment;this.users=users;this.jdbc=jdbc;this.json=json;this.history=history;}
 public Actor require(Actor actor){
  if(actor.userId()!=null){var account=users.findById(actor.userId()).orElseThrow(()->DomainException.conflict("Persisted human operator required"));if(!Boolean.TRUE.equals(account.getIsActive())||!account.getUsername().equals(actor.name()))throw DomainException.conflict("Active matching human operator required");return actor;}
  var auth=SecurityContextHolder.getContext().getAuthentication();
  if(!environment.acceptsProfiles(Profiles.of("dev"))||auth==null||!auth.isAuthenticated()||!auth.getName().equals(actor.name())||!actor.name().equals(environment.getProperty("app.dev.username"))||auth.getAuthorities().stream().noneMatch(a->"ROLE_ADMIN".equals(a.getAuthority())))throw DomainException.conflict("Authenticated persisted human operator required");
  jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(?,0))","operator-identity:"+actor.name());
  var existing=users.findByUsername(actor.name());
  if(existing.isPresent()){if(!Boolean.TRUE.equals(existing.get().getIsActive()))throw DomainException.conflict("Inactive human operator");return new Actor(existing.get().getId(),actor.name());}
  var account=new UserAccount();account.setUsername(actor.name());account.setEmail("local-"+UUID.randomUUID()+"@example.invalid");account.setFullName("Local development operator ("+actor.name()+")");account.setMetadata(json.valueToTree(Map.of("origin","EXISTING_DEV_AUTHENTICATION","loginCredentialsCreated",false,"rolesGranted",false)));users.saveAndFlush(account);
  var persisted=new Actor(account.getId(),actor.name());history.audit(persisted,"operator.local_identity.recorded","user",account.getId(),null,null,Map.of("username",actor.name()),Map.of("source",OperatorTestRegistry.SOURCE,"loginCredentialsCreated",false,"rolesGranted",false));return persisted;
 }
}
