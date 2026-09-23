package com.incidentresolution.incident.repository;

import com.incidentresolution.incident.entity.ManagedService;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface ManagedServiceRepository extends JpaRepository<ManagedService, UUID> {
    java.util.Optional<ManagedService> findByName(String name);
}
