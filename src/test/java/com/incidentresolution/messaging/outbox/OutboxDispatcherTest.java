package com.incidentresolution.messaging.outbox;

import com.incidentresolution.observability.TraceBridge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class OutboxDispatcherTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final SimpleMeterRegistry metrics = new SimpleMeterRegistry();
    private final OutboxDispatcher dispatcher = new OutboxDispatcher(jdbc, kafka, null,
        new TraceBridge(mock(), mock()), metrics);

    @Test
    void jitterIsBoundedEvenAfterAnExtendedOutage() {
        assertThat(OutboxDispatcher.retrySeconds(0)).isBetween(3, 5);
        assertThat(OutboxDispatcher.retrySeconds(2)).isBetween(10, 20);
        assertThat(OutboxDispatcher.retrySeconds(Integer.MAX_VALUE)).isBetween(150, 300);
    }

    @Test
    void failedAcknowledgementRetainsEventAndRetriesWithSameKey() {
        when(jdbc.queryForList(OutboxDispatcher.CLAIM)).thenReturn(List.of(
            Map.of("sequence", 42L, "aggregate_id", "incident", "payload", "event", "attempts", 0)));
        when(kafka.send(anyString(), eq("incident"), eq("event")))
            .thenReturn(CompletableFuture.failedFuture(new RuntimeException("offline")))
            .thenReturn(CompletableFuture.completedFuture(null));
        assertThat(dispatcher.publishNext()).isFalse();
        verify(jdbc).update(contains("attempts=attempts+1"), anyInt(), eq(42L));
        verify(jdbc, never()).update(contains("published_at=now()"), eq(42L));
        assertThat(dispatcher.publishNext()).isTrue();
        verify(jdbc).update(contains("published_at=now()"), eq(42L));
        assertThat(metrics.get("platform.kafka.producer.failures").counter().count()).isOne();
    }
}
