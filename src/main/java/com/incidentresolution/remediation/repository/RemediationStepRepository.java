package com.incidentresolution.remediation.repository;

import com.incidentresolution.remediation.entity.RemediationStep;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RemediationStepRepository extends JpaRepository<RemediationStep, UUID> {
    java.util.List<RemediationStep> findByRemediationPlanIdOrderByStepOrderAsc(UUID planId);
}
