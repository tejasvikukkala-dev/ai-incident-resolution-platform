package com.incidentresolution.remediation.operator;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.incidentresolution.common.security.ActorResolver;
import com.incidentresolution.remediation.dto.RemediationResponse;
@RestController @RequestMapping("/api/v1/operator-tests")
public class OperatorLocalTestController {
 public record Request(@NotNull UUID requestId,@NotBlank @Size(max=2000) String reason){}
 private final OperatorLocalTestService service;private final ActorResolver actors;
 public OperatorLocalTestController(OperatorLocalTestService service,ActorResolver actors){this.service=service;this.actors=actors;}
 @PostMapping("/scale") public ResponseEntity<RemediationResponse> prepare(@Valid @RequestBody Request request){return ResponseEntity.status(201).body(service.prepare(request.requestId(),request.reason(),actors.current()));}
}
