package com.incidentresolution.alert.controller;

import com.incidentresolution.alert.dto.*;
import com.incidentresolution.alert.service.AlertService;
import com.incidentresolution.common.security.ActorResolver;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {
    private final AlertService service;private final ActorResolver actors;
    public AlertController(AlertService service,ActorResolver actors) {this.service=service;this.actors=actors;}
    @PostMapping public ResponseEntity<AlertResponse> ingest(@Valid @RequestBody AlertRequest request) {
        var result=service.ingest(request,actors.current());return ResponseEntity.created(URI.create("/api/v1/alerts/"+result.id())).body(result);
    }
    @GetMapping("/{id}") public AlertResponse get(@PathVariable UUID id) {return service.findById(id);}
}
