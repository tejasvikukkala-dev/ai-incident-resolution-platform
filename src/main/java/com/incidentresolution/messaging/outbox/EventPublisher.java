package com.incidentresolution.messaging.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentresolution.messaging.event.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EventPublisher {
    @org.springframework.beans.factory.annotation.Autowired(required=false) private com.incidentresolution.observability.TraceBridge traces;
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    public EventPublisher(JdbcTemplate jdbc, ObjectMapper json) { this.jdbc = jdbc; this.json = json; }
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(UUID aggregateId, UUID correlationId, Events.Payload payload) {
        var event = new DomainEvent<>(UUID.randomUUID(), 1, payload.eventType(), aggregateId,
            correlationId, OffsetDateTime.now(), payload);
        try {
            jdbc.update("insert into event_outbox(event_id,aggregate_id,event_type,envelope,trace_parent) values (?,?,?,?::jsonb,?)",
                event.eventId(), aggregateId, event.eventType(), json.writeValueAsString(event),traces==null?null:traces.capture());
        } catch (JsonProcessingException exception) { throw new IllegalStateException("Event serialization failed", exception); }
    }
}
