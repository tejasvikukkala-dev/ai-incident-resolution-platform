package com.incidentresolution.analysis.controller;

import com.incidentresolution.analysis.dto.AnalysisResponse;
import com.incidentresolution.analysis.service.AnalysisService;
import com.incidentresolution.common.security.ActorResolver;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents/{id}/analysis")
public class AnalysisController {
    private final AnalysisService service;private final ActorResolver actors;
    public AnalysisController(AnalysisService service,ActorResolver actors) {this.service=service;this.actors=actors;}
    @PostMapping public ResponseEntity<AnalysisResponse> request(@PathVariable UUID id) {return ResponseEntity.accepted().body(service.request(id,actors.current()));}
    @GetMapping public List<AnalysisResponse> list(@PathVariable UUID id) {return service.list(id);}
}
