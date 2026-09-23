package com.incidentresolution.audit.service;

import com.incidentresolution.audit.dto.AuditResponse;
import java.util.UUID;
import org.springframework.data.domain.*;

public interface AuditService { Page<AuditResponse> list(UUID correlationId,Pageable page); }
