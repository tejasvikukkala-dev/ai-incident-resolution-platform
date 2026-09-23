# Phase 5: local operational intelligence

## Start and use

Requires Java 17+, Node 22.12+, Docker Desktop, Python 3, and the existing Ollama models (`qwen3:4b-instruct`, `nomic-embed-text:v1.5`). No additional model download is required.

```sh
# In the project root, with Docker Desktop running:
export PATH="/Applications/Docker.app/Contents/Resources/bin:$PATH"
export DOCKER_HOST="unix://$HOME/.docker/run/docker.sock"
python3 scripts/setup-observability.py
./mvnw -B -ntp clean package
docker compose up -d --build --wait --wait-timeout 180
export OPERATIONAL_EVIDENCE_ENABLED=true VERIFICATION_PROVIDER=prometheus
python3 scripts/run-observed-backend.py
```

In another terminal:

```sh
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open the [console](http://127.0.0.1:5173), [Prometheus](http://127.0.0.1:9090), or [Grafana](http://127.0.0.1:3000). Use the configured backend account for the console. Grafana username is `admin`; its generated local password is in `.local/observability/grafana-password`. Credentials are not embedded in frontend source. Setup is idempotent and preserves existing secrets. Never commit `.local/`.

The backend helper reads the generated metrics/webhook passwords. Explicit environment variables override its defaults: set `VERIFICATION_PROVIDER=simulated` for the earlier simulated workflow. Set `OPERATIONAL_EVIDENCE_ENABLED=false` to disable monitoring context. Normal automated tests use mocks and do not require Prometheus or Ollama. Stop the backend before rebuilding its running JAR. Do not remove PostgreSQL volumes or change applied migrations.

## Architecture and data

Spring Boot Actuator/Micrometer → authenticated Prometheus scrape → recording and alert rules → Alertmanager → dedicated authenticated webhook → existing alert/outbox/Kafka/correlation pipeline.

Micrometer tracing bridges to OpenTelemetry, exports OTLP/HTTP to the collector, and stores traces in Tempo. HTTP, Kafka template/listener, repository methods, AI calls, RAG, remediation, and verification have observations. W3C trace parents survive the transactional outbox and delayed verification jobs. REST correlation IDs are validated UUIDs, returned in a header, and retained by the existing domain event envelope. Trace export strips SQL statements, full URLs, exception messages, and stack traces. No prompts or payloads are recorded in custom spans or metric labels.

V5 is additive: `deployments`, `service_dependencies`, `verification_jobs`, and `event_outbox.trace_parent`. V1–V4 are unchanged. The local database has applied V5 successfully; it must now also remain immutable.

Deployment matching uses the same service and environment, only changes before incident detection, and a configurable lookback (default 30 minutes). Results explicitly describe temporal correlation, not causation. Dependencies are declared immediate upstream/downstream relationships in PostgreSQL, not inferred topology or a graph database.

The RCA context stores linked alerts, timeline, historical RAG context, structured measured evidence, recent deployment changes, and declared dependencies. Missing metric values remain null with `INSUFFICIENT_DATA`; they never become invented zeros or measured evidence references. Prompts distinguish current observations, historical examples, and correlated changes. For monitored incidents, the output schema only offers actions whose required target identifiers are present in structured current incident fields; historical-only targets are excluded. `NO_ACTION` is always available. Sanitized failure codes distinguish target, evidence-reference, confidence, uncertainty, and structural validation failures. Human approval remains mandatory.

## APIs added

| Method | Endpoint | Purpose |
|---|---|---|
| POST / GET | `/api/v1/deployments` | Record / list deployment changes |
| POST / GET | `/api/v1/services` | Register / list normalized service names |
| GET | `/api/v1/services/{id}/deployments` | Service deployment history |
| POST | `/api/v1/service-dependencies` | Declare a typed relationship |
| GET | `/api/v1/services/{id}/dependencies` | Immediate upstream/downstream relationships |
| GET | `/api/v1/incidents/{id}/operational-context` | Current monitoring evidence and correlated context |
| POST | `/api/v1/integrations/prometheus/alerts` | Normalize Alertmanager firing alerts into existing ingestion |
| GET | `/actuator/prometheus` | Protected scrape endpoint |

Existing `/api/v1/operations/health` now includes Prometheus, Grafana, and UP/DOWN/DEGRADED/UNKNOWN reporting. Grafana failure does not take down incident APIs or application readiness. The webhook uses a separate INGESTOR account and is the only new CSRF exemption; that account cannot read incident APIs. Resolved monitoring notifications never resolve incidents. Duplicate webhook alerts are idempotent.

## Evidence and verification

Prometheus range queries use a 5-second step and short lookback. Responses must contain finite, nonnegative, ordered samples covering the requested window; gaps, warnings, stale/partial data, invalid responses, and unavailable endpoints become `INSUFFICIENT_DATA`. Evidence contains metric, value, unit, start/end time, observation time, source, threshold, sample count, status, and explanation. Values summarize the maximum observed value across the window and matching series.

Default required checks: HTTP error ratio ≤ 0.01, p95 latency ≤ 0.5 seconds, CPU ratio ≤ 0.85, memory ratio ≤ 0.9. Pod restarts and Kafka consumer lag are optional because this stack does not install workload-specific exporters. Their missing data remains visible. Recording rules include scrape health guards so a down target cannot reuse stale values as healthy evidence.

After dry-run execution, a durable job waits for the configured settling period (30 seconds) plus verification window (30 seconds). It compares the window before execution with the window after settling. It persists before/after values, thresholds, timestamps, provider, and per-check decisions. All required checks need both complete windows and healthy after values. A breach fails verification. Missing required evidence produces `INSUFFICIENT_DATA`, mapped to the existing FAILED verification/incident states. Neither missing data nor an Alertmanager resolved notification can resolve an incident.

Real measured recovery does not prove that a recommended action caused it. The demo explicitly restores its local workload separately from dry-run execution, and incident memory preserves that distinction.

## Metrics and dashboards

Standard metrics include HTTP counts/latency/errors, JVM CPU/memory/threads, Hikari pool usage, and practical Kafka client/observation metrics. Custom families include:

- `platform_incidents`, `platform_incidents_created`, `platform_incidents_resolved`, `platform_incidents_mttr_seconds`
- `platform_rca_jobs`, `platform_rca_confidence`, `platform_ai_requests`
- `platform_ai_duration_seconds_*` (bounded capability/outcome labels), `platform_rag_duration_seconds_*`, `platform_similarity_duration_seconds_*`
- `platform_remediation_executions`, `platform_remediation_duration_seconds_*`
- `platform_verification_results`, `platform_verification_duration_seconds_*`
- `platform_kafka_produced_total`, `platform_kafka_consumed_total`, producer/failure/retry/DLT counters
- `platform_metrics_refresh_healthy`

Retry/DLT counters are registered on their first occurrence, so that Grafana panel shows “No data” until such an event occurs in this process. Persisted workflow counts refresh every 10 seconds; timers and event attempt counters update in-process. Labels use bounded statuses, severities, capabilities, and internal consumer names. Incident IDs, arbitrary service names, prompts, and secrets are not custom metric labels.

Provisioned dashboards in the **Incident Platform** folder:

- [Application](http://127.0.0.1:3000/d/application): traffic, latency, errors, JVM, threads, connection pool, Kafka.
- [Incident platform](http://127.0.0.1:3000/d/incident-platform): incident counts/severity, MTTR, RCA latency/confidence, remediation, verification, RAG, Kafka retries/DLT.

Grafana's Explore view includes the Tempo datasource for traces. Prometheus retains three days locally; Tempo uses ephemeral local storage with a 24-hour retention setting. These are development defaults.

## Repeatable demo and tests

```sh
export DEMO_USER='<your backend username>' DEMO_PASSWORD='<your backend password>'
python3 -u scripts/phase5-demo.py
# Screenshots / browser checks after a successful demo:
(cd frontend && node e2e/phase5.mjs)

./mvnw -B -ntp -Pintegration clean verify
npm --prefix frontend test
npm --prefix frontend run build
```

The demo creates a declared dependency and recent deployment, degrades a bounded local HTTP workload, waits for Prometheus/Alertmanager ingestion, collects actual measurements, asks Ollama for grounded RCA, obtains human-equivalent explicit test approval, performs a dry run, restores only the synthetic workload, and waits for measured verification. It repeats with the first resolved incident as historical memory. Results are in `docs/phase5-demo`; screenshots are in `docs/phase5-screenshots`. Run against an idle local demo service; an interrupted run may leave an open incident within the normal five-minute correlation window. Finish/review it or wait for that window before starting a fresh demo.

The demo produces real local records and audit history. It never executes AI-generated commands. Automated tests mock monitoring and AI; the integration profile uses isolated Testcontainers and exercises the existing backend lifecycle.

## Limits and next phase

This is a local observability deployment, not production SSO, production alert tuning, high-availability monitoring, or production auto-remediation. No Kubernetes/SSH executor is present. Database spans measure repository calls rather than exposing SQL-level payloads. Pod/restart and consumer-lag verification require appropriate exporters and scoped recording rules. Small local models can still draw weak hypotheses; validation and human approval reduce risk but do not establish causality. The frontend retains its existing large-bundle build advisory.

Phase 6 can add authenticated deployment ingestion from CI/CD, real service exporters, operational threshold tuning, durable production trace storage, and tightly scoped, separately approved remediation adapters with rollback and authorization controls.

## Recorded verification result

The final two-cycle live demo passed. Historical incident `5eb39663-5c0b-442b-b85a-78df614dc8a9` and current incident `26258dc7-b181-4256-9541-f6104fad3a45` both reached RESOLVED after measured HTTP error ratios decreased from 0.3333 to 0.0. Historical retrieval included the first incident at 0.9184 similarity. Both AI analyses used Ollama and persisted operational/deployment context. Verification preserved the missing optional restart/lag observations without treating them as measured zeros. The synthetic workload was left healthy.

Backend: 86 passed, 1 optional live-AI test skipped, no failures/errors; frontend: 9 passed; backend and frontend builds passed. Live model behavior was exercised separately by the demo. Earlier failed AI attempts remain in audit/history and diagnostic artifacts; no database history was deleted.

The dashboard provisioning uses Grafana’s [classic dashboard JSON model](https://grafana.com/docs/grafana/latest/visualizations/dashboards/build-dashboards/view-dashboard-json-model/). Browser checks wait for actual panel titles and monitoring data, rather than assuming a loaded page means its asynchronous panels have rendered.
