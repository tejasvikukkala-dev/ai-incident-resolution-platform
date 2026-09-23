package com.incidentresolution.messaging.event;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class EventReader {
    private final ObjectMapper json;
    public EventReader(ObjectMapper json) { this.json=json; }
    public <T> DomainEvent<T> read(String wire,String expectedType,Class<T> payloadType) {
        try {
            DomainEvent<JsonNode> event=json.readValue(wire,new TypeReference<DomainEvent<JsonNode>>() {});
            if (event.schemaVersion()!=1 || event.eventId()==null || event.aggregateId()==null || event.correlationId()==null || event.timestamp()==null || event.payload()==null || event.eventType()==null)
                throw new IllegalArgumentException("Invalid or unsupported event envelope");
            if (!expectedType.equals(event.eventType())) return null;
            return new DomainEvent<>(event.eventId(),event.schemaVersion(),event.eventType(),event.aggregateId(),event.correlationId(),event.timestamp(),json.treeToValue(event.payload(),payloadType));
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) { throw new IllegalArgumentException("Invalid event JSON",exception); }
    }
    public void requireAggregate(java.util.UUID envelopeId,java.util.UUID payloadId) {
        if (payloadId==null || !Objects.equals(envelopeId,payloadId)) throw new IllegalArgumentException("Event aggregate does not match payload");
    }
}
