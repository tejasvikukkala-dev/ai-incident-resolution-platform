package com.incidentresolution.correlation.messaging;

import com.incidentresolution.correlation.service.CorrelationService;
import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.messaging.event.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AlertIngestedListener {
    private final EventReader reader;private final CorrelationService service;
    public AlertIngestedListener(EventReader reader,CorrelationService service) {this.reader=reader;this.service=service;}
    @KafkaListener(topics=KafkaConfig.DOMAIN_EVENTS_TOPIC,groupId="correlation-v1")
    public void consume(String wire) {
        var event=reader.read(wire,"alert.ingested",Events.AlertIngested.class);
        if(event==null) return;
        reader.requireAggregate(event.aggregateId(),event.payload().alertId());
        service.correlate(event.eventId(),event.payload().alertId());
    }
}
