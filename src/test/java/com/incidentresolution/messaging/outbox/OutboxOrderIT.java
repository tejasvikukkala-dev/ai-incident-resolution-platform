package com.incidentresolution.messaging.outbox;

import com.incidentresolution.messaging.inbox.EventInbox;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class OutboxOrderIT {
    @Container
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>(DockerImageName
        .parse("pgvector/pgvector:0.8.2-pg16-bookworm").asCompatibleSubstituteFor("postgres"));

    @Test
    void delayedPredecessorFencesOnlyItsAggregateAndRollbackAllowsRedelivery() {
        var source = new DriverManagerDataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword());
        Flyway.configure().dataSource(source).load().migrate();
        var jdbc = new JdbcTemplate(source);
        UUID first = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        for (UUID aggregate : new UUID[]{first, first, other}) {
            jdbc.update("insert into event_outbox(event_id,aggregate_id,event_type,envelope) values (?,?,'test','{}')",
                UUID.randomUUID(), aggregate);
        }
        jdbc.update("update event_outbox set next_attempt_at=now()+interval '1 hour' where sequence=1");
        assertThat(jdbc.queryForMap(OutboxDispatcher.CLAIM)).containsEntry("aggregate_id", other);

        var inbox = new EventInbox(jdbc);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        tx.executeWithoutResult(status -> {
            assertThat(inbox.firstDelivery("example", first)).isTrue();
            status.setRollbackOnly();
        });
        tx.executeWithoutResult(status -> assertThat(inbox.firstDelivery("example", first)).isTrue());
        tx.executeWithoutResult(status -> {
            assertThat(inbox.firstDelivery("example", first)).isFalse();
            assertThat(inbox.firstDelivery("independent", first)).isTrue();
        });
    }
}
