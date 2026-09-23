package com.incidentresolution.incident.repository;

import com.incidentresolution.incident.entity.IncidentAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface IncidentAlertRepository extends JpaRepository<IncidentAlert, UUID> {
    boolean existsByAlertId(UUID alertId);
    java.util.List<IncidentAlert> findByIncidentIdOrderByAddedAtAsc(UUID incidentId);
}
