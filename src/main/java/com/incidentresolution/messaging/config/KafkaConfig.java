package com.incidentresolution.messaging.config;

import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableScheduling
public class KafkaConfig {
    public static final String DOMAIN_EVENTS_TOPIC = "incident-resolution.domain-events.v1";
    public static final String DEAD_LETTER_TOPIC = DOMAIN_EVENTS_TOPIC + ".DLT";
    @Bean(destroyMethod = "close") AdminClient kafkaHealthClient(KafkaProperties properties) {
        var settings = properties.buildAdminProperties(null);
        settings.put(AdminClientConfig.REQUEST_TIMEOUT_MS_CONFIG, 3000);
        settings.put(AdminClientConfig.DEFAULT_API_TIMEOUT_MS_CONFIG, 5000);
        return AdminClient.create(settings);
    }
    @Bean @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.events.create-topics",havingValue="true",matchIfMissing=true)
    NewTopic domainEventsTopic(@org.springframework.beans.factory.annotation.Value("${app.events.partitions:1}") int partitions,@org.springframework.beans.factory.annotation.Value("${app.events.replicas:1}") int replicas) { return TopicBuilder.name(DOMAIN_EVENTS_TOPIC).partitions(partitions).replicas(replicas).build(); }
    @Bean @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.events.create-topics",havingValue="true",matchIfMissing=true)
    NewTopic deadLetterTopic(@org.springframework.beans.factory.annotation.Value("${app.events.partitions:1}") int partitions,@org.springframework.beans.factory.annotation.Value("${app.events.replicas:1}") int replicas) { return TopicBuilder.name(DEAD_LETTER_TOPIC).partitions(partitions).replicas(replicas).build(); }
    @Bean DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template,io.micrometer.core.instrument.MeterRegistry metrics) {
        var recoverer = new DeadLetterPublishingRecoverer(template, (record, error) -> new TopicPartition(DEAD_LETTER_TOPIC, record.partition()));
        recoverer.setFailIfSendResultIsError(true);
        var handler=new DefaultErrorHandler((record,error)->{recoverer.accept(record,error);metrics.counter("platform.kafka.dlt").increment();},new FixedBackOff(1000,3));
        handler.setRetryListeners((record,error,attempt)->{metrics.counter("platform.kafka.failed").increment();if(attempt>1)metrics.counter("platform.kafka.retries").increment();});return handler;
    }
}
