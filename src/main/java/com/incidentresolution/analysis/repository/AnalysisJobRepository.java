package com.incidentresolution.analysis.repository;

import com.incidentresolution.analysis.entity.AnalysisJob;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AnalysisJobRepository extends JpaRepository<AnalysisJob, UUID> {
    java.util.List<AnalysisJob> findByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
