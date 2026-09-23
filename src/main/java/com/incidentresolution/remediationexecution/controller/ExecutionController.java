package com.incidentresolution.remediationexecution.controller;

import com.incidentresolution.remediationexecution.service.RemediationExecutionService;
import com.incidentresolution.remediationexecution.dto.ExecutionResponse;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents/{id}/executions")
public class ExecutionController {
    private final RemediationExecutionService service;
    public ExecutionController(RemediationExecutionService service) {this.service=service;}
    @GetMapping public List<ExecutionResponse> list(@PathVariable UUID id) {return service.list(id);}
}
