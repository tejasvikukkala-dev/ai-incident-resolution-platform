package com.incidentresolution.incident.controller;

import com.incidentresolution.incident.dto.*;
import com.incidentresolution.incident.service.IncidentService;
import com.incidentresolution.common.security.ActorResolver;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.data.domain.*;
import com.incidentresolution.common.model.PageResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated
@RequestMapping("/api/v1/incidents")
public class IncidentController {
    private final IncidentService service;private final ActorResolver actors;
    public IncidentController(IncidentService service,ActorResolver actors) {this.service=service;this.actors=actors;}
    @GetMapping public PageResponse<IncidentResponse> list(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt"))));
    }
    @GetMapping("/{id}") public IncidentResponse get(@PathVariable UUID id) {return service.findById(id);}
    @GetMapping("/number/{incidentNumber}") public IncidentResponse number(@PathVariable String incidentNumber) {return service.findByNumber(incidentNumber);}
    @PatchMapping("/{id}/status") public IncidentResponse status(@PathVariable UUID id,@Valid @RequestBody IncidentRequests.StatusChange request) {return service.changeStatus(id,request,actors.current());}
    @PatchMapping("/{id}/assign") public IncidentResponse assign(@PathVariable UUID id,@Valid @RequestBody IncidentRequests.Assignment request) {return service.assign(id,request,actors.current());}
}
