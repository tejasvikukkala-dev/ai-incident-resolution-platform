package com.incidentresolution.operations;
import com.incidentresolution.common.model.PageResponse;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import java.util.*;
@RestController @Validated @RequestMapping("/api/v1/operations")
public class OperationsController {
    private final OperationsService service;private final SystemHealthService health;
    public OperationsController(OperationsService service,SystemHealthService health){this.service=service;this.health=health;}
    @GetMapping("/session") public Map<String,Object> session(Authentication a){return Map.of("username",a.getName(),"roles",a.getAuthorities().stream().map(v->v.getAuthority().replace("ROLE_","")).toList());}
    @GetMapping("/dashboard") public Map<String,Object> dashboard(){return service.dashboard();}
    @GetMapping("/incidents") public PageResponse<JsonNode> incidents(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="") @Size(max=200) String search,@RequestParam(defaultValue="") String severity,@RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String environment,@RequestParam(defaultValue="false") boolean active,@RequestParam(defaultValue="detectedAt") String sort,@RequestParam(defaultValue="desc") String direction){return service.incidents(page,size,search,severity,status,environment,active,sort,direction);}
    @GetMapping("/approvals") @PreAuthorize("hasAnyRole('ADMIN','APPROVER')") public PageResponse<JsonNode> approvals(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return service.approvals(page,size);}
    @GetMapping("/runbooks") public PageResponse<JsonNode> runbooks(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="") @Size(max=200) String search,@RequestParam(defaultValue="") String status){return service.runbooks(page,size,search,status);}
    @GetMapping("/audit") @PreAuthorize("hasAnyRole('ADMIN','SRE')") public PageResponse<JsonNode> audit(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size,@RequestParam(defaultValue="") @Size(max=200) String search,@RequestParam(defaultValue="") String action,@RequestParam(defaultValue="") String entity,@RequestParam(defaultValue="") String from,@RequestParam(defaultValue="") String to){return service.audit(page,size,search,action,entity,from,to);}
    @GetMapping("/health") public Map<String,Object> health(){return health.status();}
}
