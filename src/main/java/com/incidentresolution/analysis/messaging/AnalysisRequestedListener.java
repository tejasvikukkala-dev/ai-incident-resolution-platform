package com.incidentresolution.analysis.messaging;

import com.incidentresolution.analysis.service.AnalysisService;
import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.messaging.event.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AnalysisRequestedListener {
    private final EventReader reader;private final AnalysisService service;
    public AnalysisRequestedListener(EventReader reader,AnalysisService service) {this.reader=reader;this.service=service;}
    @KafkaListener(topics=KafkaConfig.DOMAIN_EVENTS_TOPIC,groupId="analysis-v1")
    public void consume(String wire) {
        var event=reader.read(wire,"incident.analysis.requested",Events.AnalysisRequested.class);
        if(event==null) return;
        reader.requireAggregate(event.aggregateId(),event.payload().incidentId());
        service.complete(event.eventId(),event.payload().incidentId(),event.payload().analysisJobId());
    }
}
