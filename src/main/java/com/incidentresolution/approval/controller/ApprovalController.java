package com.incidentresolution.approval.controller;

import com.incidentresolution.approval.dto.*;
import com.incidentresolution.approval.service.ApprovalService;
import com.incidentresolution.common.security.ActorResolver;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.data.domain.*;
import com.incidentresolution.common.model.PageResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @Validated
@RequestMapping("/api/v1/approvals")
public class ApprovalController {
    private final ApprovalService service;private final ActorResolver actors;
    public ApprovalController(ApprovalService service,ActorResolver actors) {this.service=service;this.actors=actors;}
    @GetMapping("/pending") public PageResponse<ApprovalResponse> pending(@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size) {return PageResponse.from(service.pending(PageRequest.of(page,size,Sort.by("requestedAt"))));}
    @PostMapping("/{id}/renew") public ApprovalResponse renew(@PathVariable UUID id,@Valid @RequestBody ApprovalDecision request) {return service.renew(id,request,actors.current());}
    @PostMapping("/{id}/approve") public ApprovalResponse approve(@PathVariable UUID id,@Valid @RequestBody ApprovalDecision request) {return service.decide(id,true,request,actors.current());}
    @PostMapping("/{id}/reject") public ApprovalResponse reject(@PathVariable UUID id,@Valid @RequestBody ApprovalDecision request) {return service.decide(id,false,request,actors.current());}
}
