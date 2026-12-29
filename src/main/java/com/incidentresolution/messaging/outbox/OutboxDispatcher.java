package com.incidentresolution.messaging.outbox;

import com.incidentresolution.messaging.config.KafkaConfig;
import com.incidentresolution.observability.TraceBridge;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.ThreadLocalRandom;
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
    // A delayed or locked predecessor still fences later rows for the same Kafka key.
    static final String CLAIM = """
        select sequence, aggregate_id, trace_parent, envelope::text as payload, attempts
        from event_outbox e
        where published_at is null and next_attempt_at <= now()
          and not exists (
            select 1 from event_outbox earlier
            where earlier.aggregate_id = e.aggregate_id
              and earlier.sequence < e.sequence and earlier.published_at is null
          )
        order by sequence limit 1 for update of e skip locked
        """;
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transactions;
    private final TraceBridge traces;
    private final MeterRegistry metrics;

    public OutboxDispatcher(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                            TransactionTemplate transactions, TraceBridge traces, MeterRegistry metrics) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.transactions = transactions;
        this.traces = traces;
        this.metrics = metrics;
    }

    @Scheduled(fixedDelayString = "${app.events.poll-delay-ms:500}")
    public void dispatch() {
        for (int i = 0; i < 50 && !Thread.currentThread().isInterrupted(); i++) {
            if (!Boolean.TRUE.equals(transactions.execute(status -> publishNext()))) return;
        }
    }

    static int retrySeconds(int attempts) {
        int ceiling = Math.min(300, 5 << Math.min(attempts, 6));
        return ThreadLocalRandom.current().nextInt((ceiling + 1) / 2, ceiling + 1);
    }

    boolean publishNext() {
        var rows = jdbc.queryForList(CLAIM);
        if (rows.isEmpty()) return false;
        var row = rows.get(0);
        long sequence = ((Number) row.get("sequence")).longValue();
        String key = row.get("aggregate_id").toString();
        try {
            traces.parent((String) row.get("trace_parent"), key, () -> {
                try {
                    kafka.send(KafkaConfig.DOMAIN_EVENTS_TOPIC, key, (String) row.get("payload"))
                        .get(16, TimeUnit.SECONDS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException failure) {
                    throw new IllegalStateException(failure);
                }
            });
        } catch (RuntimeException failure) {
            int attempts = ((Number) row.get("attempts")).intValue();
            int delay = retrySeconds(attempts);
            jdbc.update("""
                update event_outbox set attempts=attempts+1,
                next_attempt_at=clock_timestamp()+make_interval(secs => ?) where sequence=?
                """, delay, sequence);
            metrics.counter("platform.kafka.producer.failures").increment();
            log.warn("Outbox sequence {} attempt {} failed ({}), retry in {}s",
                sequence, attempts + 1, org.springframework.core.NestedExceptionUtils
                    .getMostSpecificCause(failure).getClass().getSimpleName(), delay);
            return false;
        }
        jdbc.update("update event_outbox set published_at=now() where sequence=?", sequence);
        metrics.counter("platform.kafka.produced").increment();
        return true;
    }
}
