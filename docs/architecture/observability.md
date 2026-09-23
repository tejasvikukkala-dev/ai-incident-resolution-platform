# Observability

Micrometer request/JVM/pool metrics and bounded-label platform counters feed Prometheus. OTel tracing exports
to configurable `OTEL_EXPORTER_OTLP_TRACES_ENDPOINT`. Local collector forwards to Tempo; Grafana provisions
application and incident dashboards. Production can use a private OTel collector, CloudWatch logs and compatible
Prometheus/Grafana services, using a separate collector IAM identity.

REST correlation context is propagated through Kafka/outbox, AI calls, remediation and verification. Do not
attach secrets, raw prompts, alert bodies or incident IDs as unbounded metric labels. Existing IDs belong in
restricted traces/audit. Collector sampling/redaction and retention are deployment responsibilities.

OperationalEvidenceProvider returns structured windows, units, thresholds, source, availability and sample
coverage. Missing CPU/memory/latency/error evidence is never synthesized. The local demo CPU metric is process
CPU relative to its configured CPU limit, and memory is process RSS relative to its memory limit—not node metrics.
Grafana failure degrades visibility but does not stop incident CRUD. Real verification requires all mandatory
Prometheus metrics; unavailable data is INSUFFICIENT_DATA and cannot resolve an incident.

Existing dashboards: `observability/grafana/dashboards/application.json` and `incident-platform.json`.
Metrics include HTTP/JVM/Hikari, incident counts, AI latency/confidence/failure, RAG/search, Kafka production/
consumption/retry/DLT, remediation outcomes, policy denials and rollback. Consult `/actuator/prometheus` for exact
exported names; Micrometer translates dots to underscores and appends units/counter suffixes.

Production example collector/scrape artifacts are in `deploy/observability/`. The scraper uses an OIDC machine
identity with METRICS only because Basic authentication is disabled in prod. Prometheus token refresh and subject
provisioning require IdP setup. Managed AMP query authentication requires an approved SigV4-aware integration;
the current verification client supports Prometheus bearer tokens, not native AWS request signing. Use a private
compatible endpoint until that adapter is reviewed. WAF/rate-budget review artifact is in `deploy/aws/`.
