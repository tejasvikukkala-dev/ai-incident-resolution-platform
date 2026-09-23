package com.incidentresolution.audit.controller;

import com.incidentresolution.audit.dto.AuditResponse;
import com.incidentresolution.audit.service.AuditService;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.data.domain.*;
import com.incidentresolution.common.model.PageResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated
@RequestMapping("/api/v1/audit")
public class AuditController {
    private final AuditService service;
    public AuditController(AuditService service) {this.service=service;}
    @GetMapping public PageResponse<AuditResponse> list(@RequestParam(required=false) UUID correlationId,
        @RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(correlationId,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"timestamp"))));
    }
}
