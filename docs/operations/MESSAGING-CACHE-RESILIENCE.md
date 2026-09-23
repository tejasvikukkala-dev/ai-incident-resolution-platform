# Messaging, cache and external dependency resilience

MSK: use private brokers, TLS certificate validation, SASL/SCRAM-SHA-512 configured through a mounted JAAS secret.
The existing Spring Kafka configuration switches bootstrap/security properties without business-code changes.
MSK IAM auth is not bundled; choosing it requires its client plugin and separate ACL/IAM contract testing.
Provision both domain-events.v1 and matching .DLT topics with RF=3, min ISR=2, initially 3 partitions, consumer group
incident-resolution, and capacity-based retention (suggest 7 days domain / 14 days DLT, reviewed for sensitive data).
Application Kafka admin topic creation is off in prod. Grant topic produce/consume/describe and group ACLs only;
no cluster-wide admin. DLT replay is an operator-reviewed process preserving original event IDs and audit.

Redis/ElastiCache: TLS, ACL user, Multi-AZ automatic failover and encrypted snapshots if used for durable cache
features later. The current authoritative state is PostgreSQL. Redis supplies owner-token execution leases with
TTL; release compares ownership, and guard renewals must succeed before writes. Redis unavailable means real
execution cannot acquire/renew a lock. Cache reconstruction must not repeat an action or remove PostgreSQL fences.

| Dependency | Existing protection | Operational action |
|---|---|---|
| AI | Connect/request timeouts, limited attempts, exactly one corrective grounding retry | Observe failed jobs; user requests a new analysis, never automatic unlimited reanalysis |
| Prometheus | Short timeouts, complete-window coverage and stale/missing rejection | INSUFFICIENT_DATA fails verification; no fabricated pass |
| Kafka | Delivery timeout, acks/all/idempotence, bounded consumer retry + DLT | Alert on outbox age/lag/DLT; outbox retries persistently at bounded rate |
| Redis | 3s timeouts, lease ownership + TTL | Block execution and reconcile uncertain state |
| Kubernetes | 2s connect/5s request, no automatic write replay, readiness timeout | Durable fence + operator reconciliation after uncertainty |
| DB | Hikari bounds, transactional outbox, advisory locks, optimistic versions | Backpressure, pool/lock monitoring, PITR procedure |

AI scheduler is bounded to four threads but no general circuit breaker/bulkhead library is claimed. Monitor queue
age and cap inbound concurrency at the edge. Add per-provider bulkheads/circuit breakers only with measurements
and tests; do not layer retries that multiply the two-call RCA grounding budget. Graceful application shutdown is
30 seconds with 60-second pod termination allowance; terminating mid-Kubernetes operation still requires durable
reconciliation, not blind retry. Infrastructure configuration should avoid simultaneous eviction of all workers.
