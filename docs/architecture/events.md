# Event architecture

Business changes and outbox entries share a PostgreSQL transaction. A dispatcher publishes committed entries by aggregate,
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
then writes DLT. There are no separate retry topics. The dispatcher selects the earliest committed pending row for each aggregate.
SKIP LOCKED allows other instances to claim unrelated keys. A failed attempt ends the current poll,
releases the row and schedules a retry after 3–5 seconds, doubling the ceiling up to 300 seconds
with jitter. Other keys remain eligible. This provides no global ordering across aggregates.
One database connection remains occupied during each broker acknowledgement.

## Outage triage

Check producer failures, duplicate deliveries and DLT counts alongside this read-only query.

```sql
SELECT count(*) AS pending, max(attempts) AS most_retries,
       now() - min(created_at) AS oldest_age
FROM event_outbox WHERE published_at IS NULL;
```

Restore broker connectivity and watch backlog age fall. Investigate persistent failures by
sequence and event type. Never mark a failed row published to bypass ordering. For consumer DLT
recovery, correct the cause and preserve the original key and event ID during reviewed replay.
A rolled-back consumer transaction also rolls back its inbox insert.
Changing partition count can change key assignment/order; coordinate consumer lag and rollout.
