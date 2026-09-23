# Phase 5 change report

The implementation adds local monitoring and tracing, measured RCA/verification evidence, deployment correlation, declared service dependencies, Alertmanager ingestion, and evidence UI. Remediation remains a human-approved dry run. See [run/configuration guide](docs/phase5-observability.md).

## Database and architecture

V5 adds deployment and dependency tables, durable delayed verification jobs, and outbox trace context. V1–V4 hashes match the pre-phase baseline. V5 has been applied to the retained local PostgreSQL database and is now immutable too.

Micrometer/OpenTelemetry → OTLP collector → Tempo; Actuator → Prometheus → Grafana. Alertmanager uses a dedicated machine account to feed the existing alert/Kafka/correlation pipeline. Monitoring evidence and correlated deployments are supplied to RCA as distinct grounded context. Immediate dependencies are declared PostgreSQL relationships. Missing observations remain explicitly unavailable.

The Prometheus verifier stores both measurement windows and all thresholds, waits using durable jobs, and resolves only when every required metric has complete passing evidence. Missing required data maps to FAILED with an INSUFFICIENT_DATA explanation. The synthetic workload is bounded and local; its recovery is an explicit operator action separate from dry-run remediation.

## Verification

- Backend: 87 discovered, 86 passed, 1 opt-in live-AI test skipped; 0 failures/errors. Includes 12 Testcontainers integration tests.
- Frontend: 9 tests passed. Production build passed with the existing main-bundle size advisory.
- V1–V4 unchanged; V5 migration validated and applied.
- Prometheus scrapes application and demo targets; custom metrics are present.
- Grafana's provisioned Prometheus datasource health check succeeds.
- Tempo stores traces with REST, outbox/Kafka, RAG, AI, and correlation context.
- Browser checks passed for monitoring evidence, dependencies, health/Grafana navigation, provisioned panels, and workflow metric families. Screenshots were visually inspected.
- Live demo passed with Ollama, Alertmanager, real Prometheus evidence, recent deployments, dependency context, historical RAG retrieval, approval, dry-run execution, and measured resolution in both cycles. Error ratio fell from 0.3333 to 0.0 in each cycle. The newly resolved historical incident was retrieved at 0.9184 similarity. See `docs/phase5-demo/result.json`. Earlier `failed-*.json` files retain diagnostics from rejected AI attempts before the prompt/schema fixes; they are not the final result.

## Locations

- Console: http://127.0.0.1:5173
- Grafana Application: http://127.0.0.1:3000/d/application
- Grafana Incident Platform: http://127.0.0.1:3000/d/incident-platform
- Prometheus: http://127.0.0.1:9090
- Trace search: Grafana Explore → Tempo
- [Live artifacts](docs/phase5-demo)
- [Screenshots](docs/phase5-screenshots)

## New API surface

`POST/GET /api/v1/deployments`, `GET /api/v1/services/{id}/deployments`, `POST/GET /api/v1/services`, `POST /api/v1/service-dependencies`, `GET /api/v1/services/{id}/dependencies`, `GET /api/v1/incidents/{id}/operational-context`, and `POST /api/v1/integrations/prometheus/alerts`. Existing health and incident-detail APIs/UI were extended.

## Limits and next phase

Optional restart/consumer-lag data requires service-specific exporters; absence is explicit. Repository spans do not capture raw SQL. Tempo storage is local and ephemeral. AI hypotheses still require review, and dry-run success never proves that a recommended action caused recovery. Normal tests require neither live Prometheus nor a live model. Production SSO, deployment CI/CD credentials, production monitoring topology, real remediation adapters, Kubernetes/SSH execution, and AWS deployment remain outside scope.

## File inventory

Source/configuration and reviewable artifacts compared with the pre-phase snapshot: 30 modified files and 60 created files. No project source files were deleted. Generated build output (`target/`, `frontend/dist/`, Python caches, TypeScript build metadata) and dependency caches are excluded. Local secret files are listed separately without their contents.

### Modified

- [.env.example](.env.example)
- [.gitignore](.gitignore)
- [README.md](README.md)
- [compose.yml](compose.yml)
- [frontend/src/components/Common.tsx](frontend/src/components/Common.tsx)
- [frontend/src/pages/Health.tsx](frontend/src/pages/Health.tsx)
- [frontend/src/pages/IncidentDetails.tsx](frontend/src/pages/IncidentDetails.tsx)
- [frontend/src/test/pages.test.tsx](frontend/src/test/pages.test.tsx)
- [pom.xml](pom.xml)
- [src/main/java/com/incidentresolution/ai/provider/OllamaAIProvider.java](src/main/java/com/incidentresolution/ai/provider/OllamaAIProvider.java)
- [src/main/java/com/incidentresolution/ai/provider/OllamaClient.java](src/main/java/com/incidentresolution/ai/provider/OllamaClient.java)
- [src/main/java/com/incidentresolution/ai/service/RagService.java](src/main/java/com/incidentresolution/ai/service/RagService.java)
- [src/main/java/com/incidentresolution/ai/service/RcaValidator.java](src/main/java/com/incidentresolution/ai/service/RcaValidator.java)
- [src/main/java/com/incidentresolution/auth/config/AuthenticationConfig.java](src/main/java/com/incidentresolution/auth/config/AuthenticationConfig.java)
- [src/main/java/com/incidentresolution/common/config/SecurityConfig.java](src/main/java/com/incidentresolution/common/config/SecurityConfig.java)
- [src/main/java/com/incidentresolution/knowledge/service/KnowledgeServiceImpl.java](src/main/java/com/incidentresolution/knowledge/service/KnowledgeServiceImpl.java)
- [src/main/java/com/incidentresolution/messaging/config/KafkaConfig.java](src/main/java/com/incidentresolution/messaging/config/KafkaConfig.java)
- [src/main/java/com/incidentresolution/messaging/inbox/EventInbox.java](src/main/java/com/incidentresolution/messaging/inbox/EventInbox.java)
- [src/main/java/com/incidentresolution/messaging/outbox/EventPublisher.java](src/main/java/com/incidentresolution/messaging/outbox/EventPublisher.java)
- [src/main/java/com/incidentresolution/messaging/outbox/OutboxDispatcher.java](src/main/java/com/incidentresolution/messaging/outbox/OutboxDispatcher.java)
- [src/main/java/com/incidentresolution/operations/SystemHealthService.java](src/main/java/com/incidentresolution/operations/SystemHealthService.java)
- [src/main/java/com/incidentresolution/remediationexecution/service/PrometheusVerificationProvider.java](src/main/java/com/incidentresolution/remediationexecution/service/PrometheusVerificationProvider.java)
- [src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionService.java](src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionService.java)
- [src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionServiceImpl.java](src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionServiceImpl.java)
- [src/main/java/com/incidentresolution/remediationexecution/service/VerificationProperties.java](src/main/java/com/incidentresolution/remediationexecution/service/VerificationProperties.java)
- [src/main/resources/application.yml](src/main/resources/application.yml)
- [src/test/java/com/incidentresolution/AiSafetyTest.java](src/test/java/com/incidentresolution/AiSafetyTest.java)
- [src/test/java/com/incidentresolution/FoundationIT.java](src/test/java/com/incidentresolution/FoundationIT.java)
- [src/test/java/com/incidentresolution/OllamaProviderTest.java](src/test/java/com/incidentresolution/OllamaProviderTest.java)
- [src/test/java/com/incidentresolution/PrometheusVerificationTest.java](src/test/java/com/incidentresolution/PrometheusVerificationTest.java)

### Created

- [PHASE5-CHANGES.md](PHASE5-CHANGES.md)
- [docs/phase5-demo/current-context.json](docs/phase5-demo/current-context.json)
- [docs/phase5-demo/current-deployment.json](docs/phase5-demo/current-deployment.json)
- [docs/phase5-demo/current-execution.json](docs/phase5-demo/current-execution.json)
- [docs/phase5-demo/current-incident.json](docs/phase5-demo/current-incident.json)
- [docs/phase5-demo/current-plan.json](docs/phase5-demo/current-plan.json)
- [docs/phase5-demo/current-rca.json](docs/phase5-demo/current-rca.json)
- [docs/phase5-demo/failed-analysis.json](docs/phase5-demo/failed-analysis.json)
- [docs/phase5-demo/failed-executions.json](docs/phase5-demo/failed-executions.json)
- [docs/phase5-demo/failed-incident.json](docs/phase5-demo/failed-incident.json)
- [docs/phase5-demo/health.json](docs/phase5-demo/health.json)
- [docs/phase5-demo/historical-context.json](docs/phase5-demo/historical-context.json)
- [docs/phase5-demo/historical-deployment.json](docs/phase5-demo/historical-deployment.json)
- [docs/phase5-demo/historical-execution.json](docs/phase5-demo/historical-execution.json)
- [docs/phase5-demo/historical-incident.json](docs/phase5-demo/historical-incident.json)
- [docs/phase5-demo/historical-plan.json](docs/phase5-demo/historical-plan.json)
- [docs/phase5-demo/historical-rca.json](docs/phase5-demo/historical-rca.json)
- [docs/phase5-demo/infrastructure-verification.json](docs/phase5-demo/infrastructure-verification.json)
- [docs/phase5-demo/result.json](docs/phase5-demo/result.json)
- [docs/phase5-demo/similar.json](docs/phase5-demo/similar.json)
- [docs/phase5-demo/test-results.json](docs/phase5-demo/test-results.json)
- [docs/phase5-observability.md](docs/phase5-observability.md)
- [docs/phase5-screenshots/dashboard.png](docs/phase5-screenshots/dashboard.png)
- [docs/phase5-screenshots/grafana-application.png](docs/phase5-screenshots/grafana-application.png)
- [docs/phase5-screenshots/grafana-incident-platform-details.png](docs/phase5-screenshots/grafana-incident-platform-details.png)
- [docs/phase5-screenshots/grafana-incident-platform.png](docs/phase5-screenshots/grafana-incident-platform.png)
- [docs/phase5-screenshots/health.png](docs/phase5-screenshots/health.png)
- [docs/phase5-screenshots/incident-evidence.png](docs/phase5-screenshots/incident-evidence.png)
- [docs/phase5-screenshots/incident-operational-panel.png](docs/phase5-screenshots/incident-operational-panel.png)
- [frontend/e2e/phase5.mjs](frontend/e2e/phase5.mjs)
- [frontend/src/api/observability.ts](frontend/src/api/observability.ts)
- [frontend/src/components/OperationalEvidence.tsx](frontend/src/components/OperationalEvidence.tsx)
- [observability/alertmanager/alertmanager.yml](observability/alertmanager/alertmanager.yml)
- [observability/demo/Dockerfile](observability/demo/Dockerfile)
- [observability/demo/server.py](observability/demo/server.py)
- [observability/grafana/dashboards/application.json](observability/grafana/dashboards/application.json)
- [observability/grafana/dashboards/incident-platform.json](observability/grafana/dashboards/incident-platform.json)
- [observability/grafana/provisioning/dashboards/dashboards.yml](observability/grafana/provisioning/dashboards/dashboards.yml)
- [observability/grafana/provisioning/datasources/sources.yml](observability/grafana/provisioning/datasources/sources.yml)
- [observability/otel/collector.yml](observability/otel/collector.yml)
- [observability/prometheus/prometheus.yml](observability/prometheus/prometheus.yml)
- [observability/prometheus/rules.yml](observability/prometheus/rules.yml)
- [observability/tempo/tempo.yml](observability/tempo/tempo.yml)
- [scripts/phase5-demo.py](scripts/phase5-demo.py)
- [scripts/run-observed-backend.py](scripts/run-observed-backend.py)
- [scripts/setup-observability.py](scripts/setup-observability.py)
- [src/main/java/com/incidentresolution/observability/CorrelationFilter.java](src/main/java/com/incidentresolution/observability/CorrelationFilter.java)
- [src/main/java/com/incidentresolution/observability/DeploymentService.java](src/main/java/com/incidentresolution/observability/DeploymentService.java)
- [src/main/java/com/incidentresolution/observability/OperationalContextService.java](src/main/java/com/incidentresolution/observability/OperationalContextService.java)
- [src/main/java/com/incidentresolution/observability/OperationalController.java](src/main/java/com/incidentresolution/observability/OperationalController.java)
- [src/main/java/com/incidentresolution/observability/OperationalEvidenceProvider.java](src/main/java/com/incidentresolution/observability/OperationalEvidenceProvider.java)
- [src/main/java/com/incidentresolution/observability/PlatformMetrics.java](src/main/java/com/incidentresolution/observability/PlatformMetrics.java)
- [src/main/java/com/incidentresolution/observability/PrometheusAlertController.java](src/main/java/com/incidentresolution/observability/PrometheusAlertController.java)
- [src/main/java/com/incidentresolution/observability/PrometheusOperationalEvidenceProvider.java](src/main/java/com/incidentresolution/observability/PrometheusOperationalEvidenceProvider.java)
- [src/main/java/com/incidentresolution/observability/TraceBridge.java](src/main/java/com/incidentresolution/observability/TraceBridge.java)
- [src/main/java/com/incidentresolution/observability/VerificationJobRunner.java](src/main/java/com/incidentresolution/observability/VerificationJobRunner.java)
- [src/main/java/com/incidentresolution/observability/WorkflowObservation.java](src/main/java/com/incidentresolution/observability/WorkflowObservation.java)
- [src/main/resources/db/migration/V5__operational_evidence.sql](src/main/resources/db/migration/V5__operational_evidence.sql)
- [src/test/java/com/incidentresolution/OperationalEvidenceTest.java](src/test/java/com/incidentresolution/OperationalEvidenceTest.java)
- [src/test/java/com/incidentresolution/PrometheusWebhookWebTest.java](src/test/java/com/incidentresolution/PrometheusWebhookWebTest.java)

### Generated local credentials

- `.local/observability/metrics-password`
- `.local/observability/webhook-password`
- `.local/observability/grafana-password`
