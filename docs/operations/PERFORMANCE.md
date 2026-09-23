# Bounded repeatable performance smoke

Run `sh scripts/phase7/performance.sh`. It uses the normal FoundationIT isolated PostgreSQL/Redis/Kafka containers
and a random-port backend, not the retained local Kubernetes demo. It performs 5 serial alert ingestions, waits
for normal Kafka correlation, then 10 incident reads and 10 searches, sleeping between iterations. No AI request,
approval or real remediation occurs. Output: `target/phase7-performance.json` (mean and nearest-rank p95).

The request helper includes HTTP/Basic authentication and CSRF overhead for mutations. Small samples, developer
hardware and cold caches make this a repeatable smoke baseline—not a load capacity result, SLA or production
benchmark. A future capacity test should separately measure concurrency, pool saturation, Kafka backlog, AI queue
latency and pgvector growth using anonymized data. Never run uncontrolled load against production.

Recorded measurements for this phase are copied into `docs/phase7/performance-baseline.json` after successful
regression verification. No synthetic business improvement percentages are inferred from them.
