package com.incidentresolution.messaging.event;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Stable wire envelope; business payloads are defined in Events. Delivery is at least once. */
public record DomainEvent<T>(UUID eventId, int schemaVersion, String eventType,
                             UUID aggregateId, UUID correlationId,
                             OffsetDateTime timestamp, T payload) {}
