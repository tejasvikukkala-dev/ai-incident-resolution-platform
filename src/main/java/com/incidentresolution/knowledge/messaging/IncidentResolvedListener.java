package com.incidentresolution.knowledge.messaging;
import com.incidentresolution.knowledge.service.KnowledgeService;
import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.messaging.event.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class IncidentResolvedListener {
    private final EventReader reader;private final KnowledgeService service;
    public IncidentResolvedListener(EventReader reader,KnowledgeService service){this.reader=reader;this.service=service;}
    @KafkaListener(topics=KafkaConfig.DOMAIN_EVENTS_TOPIC,groupId="knowledge-v1")
    public void consume(String wire){var e=reader.read(wire,"incident.resolved",Events.IncidentResolved.class);if(e==null)return;reader.requireAggregate(e.aggregateId(),e.payload().incidentId());service.capture(e.eventId(),e.payload().incidentId());}
}
