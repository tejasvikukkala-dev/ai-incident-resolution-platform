# Component architecture

| Module | Responsibility / boundary |
|---|---|
| auth/common | Authentication, immutable actor resolution, validation, structured errors, health |
| alert/correlation | Normalization, source-scoped external IDs, deduplication, correlation window |
| incident | State machine, assignments, linked alerts, append-only timeline |
| messaging | Typed envelopes, PostgreSQL outbox/inbox, Kafka retries/DLT |
| analysis/ai | Jobs, context, provider abstraction, schemas, evidence grounding, bounded corrective retry |
| knowledge | Resolved incident memory, content hashes, pgvector similarity, draft runbooks/postmortems |
| remediation/approval | Allowlisted plans, risk, immutable approval binding, renewal; approval never dispatches real work |
| remediationexecution | Policy, explicit dispatch, durable intent, Redis lease, snapshots, API provider, verification/rollback |
| observability/operations | Metrics, deployment changes, dependencies, evidence, dashboard aggregation |
| audit | Append-only actor/action/correlation/state metadata |

Package boundaries are logical modules inside one Spring Boot deployable, not independent microservices.
React is a separate build. Application workload identity is intentionally separate from remediation identity.
The production chart does not provide an execution worker with Kubernetes privileges.
