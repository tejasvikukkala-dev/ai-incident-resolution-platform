package com.incidentresolution.messaging.event;

import java.util.UUID;

public record AlertReceived(UUID alertId, String source) {}
