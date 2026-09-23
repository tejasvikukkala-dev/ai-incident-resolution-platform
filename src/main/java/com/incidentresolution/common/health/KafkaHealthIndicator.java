package com.incidentresolution.common.health;

import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.AdminClient;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("kafka")
public class KafkaHealthIndicator implements HealthIndicator {
    private final AdminClient client;
    public KafkaHealthIndicator(AdminClient client) { this.client = client; }
    @Override public Health health() {
        try {
            var nodes = client.describeCluster().nodes().get(5, TimeUnit.SECONDS);
            return nodes.isEmpty() ? Health.down().build() : Health.up().withDetail("brokers", nodes.size()).build();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return Health.down().build();
        } catch (Exception exception) {
            return Health.down().build();
        }
    }
}
