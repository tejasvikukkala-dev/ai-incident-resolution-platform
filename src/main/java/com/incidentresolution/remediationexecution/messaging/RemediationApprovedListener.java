package com.incidentresolution.remediationexecution.messaging;

import com.incidentresolution.remediationexecution.service.RemediationExecutionService;
import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.messaging.event.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class RemediationApprovedListener {
    private final EventReader reader;private final RemediationExecutionService service;
    public RemediationApprovedListener(EventReader reader,RemediationExecutionService service) {this.reader=reader;this.service=service;}
    @KafkaListener(topics=KafkaConfig.DOMAIN_EVENTS_TOPIC,groupId="execution-v1")
    public void consume(String wire) {
        var event=reader.read(wire,"remediation.approved",Events.RemediationApproved.class);
        if(event==null) return;
        reader.requireAggregate(event.aggregateId(),event.payload().incidentId());
        service.execute(event.eventId(),event.payload().incidentId(),event.payload().planId(),event.payload().approvalId());
    }
}
