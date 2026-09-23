package com.incidentresolution.remediation.dto;

import com.incidentresolution.remediation.entity.RemediationPlan;
import com.incidentresolution.remediation.entity.RemediationStep;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;

public record RemediationRequest(@NotBlank @Size(max=500) String title,
    @Size(max=4000) String description, @NotNull RemediationPlan.RiskLevel riskLevel,
    @NotBlank @Size(max=2000) String expectedResult, @NotEmpty @Size(max=20) List<@NotNull @Valid Step> steps) {
    public record Step(@NotNull RemediationStep.ActionType actionType,
        @NotBlank @Pattern(regexp="[A-Za-z0-9._:/-]{1,200}") String target,
        @NotNull @Size(max=10) Map<@NotBlank String,@NotBlank @Size(max=200) String> parameters,
        @Valid Rollback rollback, @Min(1) @Max(300) Integer timeoutSeconds) {}
    public record Rollback(@NotNull RemediationStep.ActionType actionType,
        @NotNull @Size(max=10) Map<@NotBlank String,@NotBlank @Size(max=200) String> parameters) {}
}
