package com.incidentresolution.observability;
import com.incidentresolution.incident.service.IncidentService;import com.incidentresolution.common.model.Actor;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.util.*;import org.springframework.web.bind.annotation.*;import org.springframework.http.HttpStatus;import org.springframework.security.core.Authentication;import org.springframework.validation.annotation.Validated;
@RestController @RequestMapping("/api/v1") @Validated
public class OperationalController {
 private final DeploymentService deployments;private final OperationalContextService evidence;private final IncidentService incidents;
 public OperationalController(DeploymentService d,OperationalContextService e,IncidentService i){deployments=d;evidence=e;incidents=i;}
 @PostMapping("/deployments") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> create(@Valid @RequestBody DeploymentService.Request r,Authentication a){return deployments.create(r,new Actor(null,a.getName()));}
 @GetMapping("/deployments") public List<Map<String,Object>> list(@RequestParam(required=false) UUID serviceId,@RequestParam(defaultValue="") String environment,@RequestParam(defaultValue="50") @Min(1) @Max(100) int limit,@RequestParam(defaultValue="0") @Min(0) int offset){return deployments.list(serviceId,environment,limit,offset);}
 public record ServiceRequest(@NotBlank @Size(max=200) String name){}
 @PostMapping("/services") public Map<String,Object> register(@Valid @RequestBody ServiceRequest r,Authentication a){return deployments.register(r.name(),new Actor(null,a.getName()));}
 @GetMapping("/services") public List<Map<String,Object>> services(){return deployments.services();}
 @GetMapping("/services/{id}/deployments") public List<Map<String,Object>> listService(@PathVariable UUID id,@RequestParam(defaultValue="") String environment){deployments.requireService(id);return deployments.list(id,environment,50,0);}
 @PostMapping("/service-dependencies") @ResponseStatus(HttpStatus.CREATED) public Map<String,Object> dependency(@Valid @RequestBody DeploymentService.Dependency d,Authentication a){return deployments.dependency(d,new Actor(null,a.getName()));}
 @GetMapping("/services/{id}/dependencies") public List<Map<String,Object>> dependencies(@PathVariable UUID id){return deployments.dependencies(id);}
 @GetMapping("/incidents/{id}/operational-context") public Map<String,Object> context(@PathVariable UUID id){return evidence.context(incidents.findById(id));}
}
