# Monitoring-based verification

`VerificationProvider` extends the existing `VerificationService` contract. `SimulatedVerificationService` is selected by `VERIFICATION_PROVIDER=simulated` (the local default). `PrometheusVerificationProvider` is selected by `VERIFICATION_PROVIDER=prometheus`. There is no automatic fallback from a failed Prometheus query to a simulated pass.

```sh
export VERIFICATION_PROVIDER=prometheus
export PROMETHEUS_BASE_URL=http://127.0.0.1:9090
# Optional server-side secret:
# export PROMETHEUS_BEARER_TOKEN=...
java -jar target/incident-resolution-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
```

This phase does not deploy a Prometheus/Grafana stack. Connect an existing Prometheus server and supply metrics or recording rules scoped by `service` and `environment`. The default recording-metric contract is:

| Check | Metric | Maximum passing value | Query override | Threshold override |
|---|---|---:|---|---|
| HTTP errors | `incident:http_error_ratio` | 0.01 | `VERIFY_HTTP_QUERY` | `VERIFY_HTTP_THRESHOLD` |
| Latency | `incident:http_latency_p95_seconds` | 0.5 seconds | `VERIFY_LATENCY_QUERY` | `VERIFY_LATENCY_THRESHOLD` |
| Pod restarts | `incident:pod_restarts_5m` | 0 | `VERIFY_RESTARTS_QUERY` | `VERIFY_RESTARTS_THRESHOLD` |
| CPU | `incident:cpu_utilization_ratio` | 0.85 | `VERIFY_CPU_QUERY` | `VERIFY_CPU_THRESHOLD` |
| Memory | `incident:memory_utilization_ratio` | 0.9 | `VERIFY_MEMORY_QUERY` | `VERIFY_MEMORY_THRESHOLD` |
| Consumer lag | `incident:kafka_consumer_lag` | 1000 records | `VERIFY_KAFKA_QUERY` | `VERIFY_KAFKA_THRESHOLD` |

Each default query appends `{service="{service}",environment="{environment}"}`. Templates must contain both placeholders; values are PromQL string-escaped. Queries are deployment configuration, never accepted from the assistant or browser. The default requires all six checks; configure `app.verification.checks` in a deployment-specific YAML file for a different relevant set (1–6 checks). Do not use a boolean comparison that converts unhealthy measurements into zero: return actual measured values in the documented units.

The provider uses the [Prometheus instant query HTTP API](https://prometheus.io/docs/prometheus/latest/querying/api/), with a lookback limit and bounded request timeout. Configure `APP_VERIFICATION_TIMEOUTSECONDS` (1–5, default 2) and `APP_VERIFICATION_MAXAGESECONDS` (1–300, default 60) through Spring relaxed binding or the corresponding YAML properties.

All returned series must satisfy the threshold. Empty results, stale/future/nonfinite/negative samples, API warnings, malformed responses, timeouts and connection failures fail verification. Queries and measured values are persisted as execution evidence, with timeline/audit entries. Failed verification leaves the incident FAILED and publishes the existing remediation.failed event; it does not publish incident.resolved.

Use fresh recording rules with source-data freshness guards. An instant expression’s evaluation timestamp alone does not prove freshness of its underlying inputs; the lookback limit bounds selector lookback but cannot validate an arbitrary expression’s data provenance. This is a single post-execution snapshot, not proof of sustained recovery or causation. A later phase should add a configurable observation window and per-service verification policy.

The remediation executor remains DRY_RUN even with real Prometheus verification. Passing monitoring checks do not mean the simulator changed infrastructure. Verification currently runs in the existing execution transaction with bounded network calls (up to six checks); a durable asynchronous verification job is appropriate before production execution.

Tests use synthetic HTTP responses to exercise the Prometheus wire contract and failure behavior. No live operational Prometheus server was supplied for this phase. Normal Maven tests do not require Prometheus or Ollama.
