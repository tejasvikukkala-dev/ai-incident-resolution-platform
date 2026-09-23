package com.incidentresolution.audit.repository;

import com.incidentresolution.audit.entity.AuditEntry;
import org.springframework.data.repository.Repository;
import java.util.UUID;

public interface AuditEntryRepository extends Repository<AuditEntry, UUID> {
    AuditEntry save(AuditEntry entry);
    java.util.Optional<AuditEntry> findById(UUID id);
    org.springframework.data.domain.Page<AuditEntry> findAll(org.springframework.data.domain.Pageable pageable);
    org.springframework.data.domain.Page<AuditEntry> findByCorrelationId(UUID correlationId, org.springframework.data.domain.Pageable page);
}
