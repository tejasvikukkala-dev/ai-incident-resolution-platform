package com.incidentresolution.approval.repository;

import com.incidentresolution.approval.entity.ApprovalRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, UUID> {
    org.springframework.data.domain.Page<ApprovalRequest> findByStatus(ApprovalRequest.Status status, org.springframework.data.domain.Pageable page);
    boolean existsByRemediationPlanIdAndStatus(UUID planId, ApprovalRequest.Status status);
    java.util.Optional<ApprovalRequest> findByRemediationPlanId(UUID planId);
    @org.springframework.data.jpa.repository.Query("select a.incidentId from ApprovalRequest a where a.id=:id")
    java.util.Optional<UUID> findIncidentId(@org.springframework.data.repository.query.Param("id") UUID id);
}
