package com.incidentresolution.remediationexecution.control;
import com.incidentresolution.common.security.ActorResolver;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequestMapping("/api/v1")
public class RemediationControlController {
 private final ControlledRemediationService service;private final ActorResolver actors;
 public RemediationControlController(ControlledRemediationService service,ActorResolver actors){this.service=service;this.actors=actors;}
 @GetMapping("/approvals/{id}/execution-review") @PreAuthorize("hasAnyRole('ADMIN','APPROVER')")
 public Map<String,Object> review(@PathVariable UUID id){return service.review(id);}
 @GetMapping("/incidents/{id}/controlled-executions") public List<ControlStore.Row> list(@PathVariable UUID id){return service.list(id);}
 @GetMapping("/remediation-control") public Map<String,Object> status(){return service.status();}
 @PostMapping("/controlled-executions/{id}/dispatch") @PreAuthorize("hasRole('ADMIN')")
 public ControlStore.Row dispatch(@PathVariable UUID id,@jakarta.validation.Valid @RequestBody ControlledRemediationService.DispatchRequest request){return service.dispatch(id,request,actors.current());}
 public record StopRequest(@jakarta.validation.constraints.NotNull Boolean stopped){}
 @PostMapping("/remediation-control/emergency-stop") @PreAuthorize("hasRole('ADMIN')")
 public Map<String,Object> stop(@jakarta.validation.Valid @RequestBody StopRequest request){return service.emergencyStop(request.stopped(),actors.current());}
}
