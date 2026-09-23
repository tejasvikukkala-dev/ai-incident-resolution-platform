package com.incidentresolution.audit.mapper;

import com.incidentresolution.audit.entity.AuditEntry;
import com.incidentresolution.audit.dto.AuditSummary;
import org.springframework.stereotype.Component;

@Component
public class AuditEntryMapper {
    public AuditSummary toSummary(AuditEntry entity) {
        return entity == null ? null : new AuditSummary(entity.getId(), entity.getAction(), entity.getEntityType(), entity.getEntityId(), entity.getTimestamp());
    }
}
