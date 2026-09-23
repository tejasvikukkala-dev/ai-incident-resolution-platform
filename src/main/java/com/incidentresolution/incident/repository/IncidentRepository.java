package com.incidentresolution.incident.repository;

import com.incidentresolution.incident.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    java.util.Optional<Incident> findByIncidentNumber(String number);
    java.util.List<Incident> findByCorrelationKeyAndStatusInAndDetectedAtBetweenOrderByDetectedAtAsc(String key, java.util.Collection<Incident.Status> states, java.time.OffsetDateTime from, java.time.OffsetDateTime to);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select i from Incident i where i.id = :id")
    java.util.Optional<Incident> lockById(@org.springframework.data.repository.query.Param("id") UUID id);
}
