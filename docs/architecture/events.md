# Event architecture

Business changes and outbox entries share a PostgreSQL transaction. A dispatcher publishes ordered entries,
then marks them sent; a crash can redeliver, so inbox and database uniqueness protect consumers. Kafka producer
idempotence does not make database + broker delivery exactly-once. Persistent execution idempotency keys and
write-intent fences separately protect infrastructure operations.

The implemented topics are `incident-resolution.domain-events.v1` and its `.DLT`. Event types (not separate
topics) include alert.ingested, incident.created/updated, incident.analysis.requested/completed,
remediation.requested/approved/rejected/executed/failed and incident.resolved.
Envelope: eventId, eventType, timestamp, correlationId, aggregateId, payload, schemaVersion. Trace context is
carried by outbox/header instrumentation, while correlation IDs remain available without trace sampling.

Local topic defaults: 1 partition, replication 1. Production topics are pre-provisioned, application auto-creation
disabled; use at least replication 3, min.insync.replicas 2, matched DLT partition count and reviewed retention.
Producer acks=all and idempotence remain enabled. Existing consumer error handler retries 3 times at one second
then writes DLT. There are no separate retry topics. The outbox retains unsent data and retries every five
seconds; alert on age/attempts and investigate poison heads rather than blindly replaying indefinitely.
Changing partition count can change key assignment/order; coordinate consumer lag and rollout.
