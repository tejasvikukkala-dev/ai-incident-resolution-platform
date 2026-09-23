package com.incidentresolution.remediation.controller;

import com.incidentresolution.remediation.dto.*;
import com.incidentresolution.remediation.service.RemediationService;
import com.incidentresolution.common.security.ActorResolver;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents/{id}/remediations")
public class RemediationController {
    private final RemediationService service;private final ActorResolver actors;
    public RemediationController(RemediationService service,ActorResolver actors) {this.service=service;this.actors=actors;}
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public RemediationResponse propose(@PathVariable UUID id,@Valid @RequestBody RemediationRequest request) {return service.propose(id,request,actors.current());}
    @GetMapping public List<RemediationResponse> list(@PathVariable UUID id) {return service.list(id);}
}
