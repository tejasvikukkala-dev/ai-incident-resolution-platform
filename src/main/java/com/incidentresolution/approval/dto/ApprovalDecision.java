package com.incidentresolution.approval.dto;

import jakarta.validation.constraints.*;

public record ApprovalDecision(@NotBlank @Size(max=2000) String comments, @Size(max=64) String confirmedBinding) {
    public ApprovalDecision(String comments){this(comments,null);}
}
