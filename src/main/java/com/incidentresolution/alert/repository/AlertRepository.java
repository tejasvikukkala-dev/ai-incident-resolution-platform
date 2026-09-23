package com.incidentresolution.alert.repository;

import com.incidentresolution.alert.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {
    java.util.Optional<Alert> findBySourceAndExternalId(String source, String externalId);
    boolean existsByDedupKeyAndCreatedAtAfter(String key, java.time.OffsetDateTime since);
}
