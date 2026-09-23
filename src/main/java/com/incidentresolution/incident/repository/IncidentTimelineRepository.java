package com.incidentresolution.incident.repository;

import com.incidentresolution.incident.entity.IncidentTimeline;
import org.springframework.data.repository.Repository;
import java.util.UUID;

public interface IncidentTimelineRepository extends Repository<IncidentTimeline, UUID> {
    IncidentTimeline save(IncidentTimeline entry);
    java.util.Optional<IncidentTimeline> findById(UUID id);
    org.springframework.data.domain.Page<IncidentTimeline> findAll(org.springframework.data.domain.Pageable pageable);
    java.util.List<IncidentTimeline> findByIncidentIdOrderByCreatedAtAscIdAsc(UUID incidentId);
}
