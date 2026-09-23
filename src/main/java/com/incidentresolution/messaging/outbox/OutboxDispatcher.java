package com.incidentresolution.messaging.outbox;

import com.incidentresolution.messaging.config.KafkaConfig;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class OutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    @org.springframework.beans.factory.annotation.Autowired private com.incidentresolution.observability.TraceBridge traces;
    @org.springframework.beans.factory.annotation.Autowired private io.micrometer.core.instrument.MeterRegistry metrics;
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transactions;
    public OutboxDispatcher(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate transactions) {
        this.jdbc = jdbc; this.kafka = kafka; this.transactions = transactions;
    }
    @Scheduled(fixedDelayString = "${app.events.poll-delay-ms:500}")
    public void dispatch() {
        transactions.executeWithoutResult(status -> {
            // A shared lock preserves outbox sequence across application instances.
            Boolean leader = jdbc.queryForObject("select pg_try_advisory_xact_lock(9217602)", Boolean.class);
            if (!Boolean.TRUE.equals(leader)) return;
            var rows = jdbc.queryForList("select sequence,aggregate_id,trace_parent,envelope::text,next_attempt_at <= now() as ready from event_outbox where published_at is null order by sequence limit 50 for update");
            for (var row : rows) {
                if (!Boolean.TRUE.equals(row.get("ready"))) break;
                long sequence = ((Number) row.get("sequence")).longValue();
                try {
                    traces.parent((String)row.get("trace_parent"),row.get("aggregate_id").toString(),()->{
                        try{kafka.send(KafkaConfig.DOMAIN_EVENTS_TOPIC,row.get("aggregate_id").toString(),row.get("envelope").toString()).get(10,TimeUnit.SECONDS);}catch(Exception e){throw new IllegalStateException("Kafka delivery failed",e);}
                    });metrics.counter("platform.kafka.produced").increment();
                    jdbc.update("update event_outbox set published_at=now() where sequence=?", sequence);
                } catch (Exception exception) {
                    metrics.counter("platform.kafka.producer.failures").increment();
                    if (exception instanceof InterruptedException) Thread.currentThread().interrupt();
                    jdbc.update("update event_outbox set attempts=attempts+1,next_attempt_at=now()+interval '5 seconds' where sequence=?", sequence);
                    log.warn("Outbox delivery {} failed; retained for retry", sequence, exception);
                    break;
                }
            }
        });
    }
}
