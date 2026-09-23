package com.incidentresolution.remediationexecution.repository;

import com.incidentresolution.remediationexecution.entity.ExecutionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ExecutionRecordRepository extends JpaRepository<ExecutionRecord, UUID> {
    java.util.List<ExecutionRecord> findByIncidentIdOrderByStartedAtAsc(UUID incidentId);
    boolean existsByRemediationPlanId(UUID planId);
}
