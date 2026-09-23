package com.incidentresolution.messaging.inbox;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EventInbox {
    @org.springframework.beans.factory.annotation.Autowired(required=false) private io.micrometer.core.instrument.MeterRegistry metrics;
    private final JdbcTemplate jdbc;
    public EventInbox(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    /** Insert and business changes share one transaction; failures roll both back. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstDelivery(String consumer, UUID eventId) {
        if(metrics!=null)metrics.counter("platform.kafka.consumed","consumer",consumer).increment();
        return jdbc.update("insert into processed_events(consumer_name,event_id) values (?,?) on conflict do nothing", consumer, eventId) == 1;
    }
}
