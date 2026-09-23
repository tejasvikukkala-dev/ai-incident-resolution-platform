package com.incidentresolution.remediation.repository;

import com.incidentresolution.remediation.entity.RemediationPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RemediationPlanRepository extends JpaRepository<RemediationPlan, UUID> {
    java.util.List<RemediationPlan> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
