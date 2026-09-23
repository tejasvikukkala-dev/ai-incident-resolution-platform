package com.incidentresolution.analysis.repository;

import com.incidentresolution.analysis.entity.RcaReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface RcaReportRepository extends JpaRepository<RcaReport, UUID> {
    java.util.Optional<RcaReport> findByAnalysisJobId(UUID jobId);
}
