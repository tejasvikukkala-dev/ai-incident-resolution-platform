package com.incidentresolution.correlation.repository;

import com.incidentresolution.correlation.entity.CorrelationRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface CorrelationRuleRepository extends JpaRepository<CorrelationRule, UUID> {
}
