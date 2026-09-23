package com.incidentresolution.correlation.service;

import java.util.UUID;

public interface CorrelationService { void correlate(UUID eventId, UUID alertId); }
