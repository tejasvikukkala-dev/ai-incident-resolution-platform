package com.incidentresolution.audit.service;

import com.incidentresolution.audit.dto.AuditResponse;
import com.incidentresolution.audit.repository.AuditEntryRepository;
import java.util.UUID;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditServiceImpl implements AuditService {
    private final AuditEntryRepository audits;
    public AuditServiceImpl(AuditEntryRepository audits) { this.audits=audits; }
    @Transactional(readOnly=true) public Page<AuditResponse> list(UUID correlationId,Pageable page) {
        var result=correlationId==null?audits.findAll(page):audits.findByCorrelationId(correlationId,page);
        return result.map(a -> new AuditResponse(a.getId(),a.getActorUserId(),a.getActorService(),a.getAction(),a.getEntityType(),a.getEntityId(),a.getTimestamp(),a.getCorrelationId(),a.getPreviousState(),a.getNewState(),a.getMetadata()));
    }
}
