# System overview

An incident-resolution control plane combines operational evidence, asynchronous workflows, advisory AI and
explicitly authorized actions. PostgreSQL is authoritative. Kafka transports durable outbox events; Redis
provides execution leases, not durable execution truth. React calls DTO APIs; JPA entities are not exposed.

```mermaid
flowchart LR
  UI[React operations console] --> API[Spring Boot REST / OIDC]
  Monitoring[Prometheus / alert webhook] --> API
  API --> DB[(PostgreSQL + pgvector)]
  API --> Outbox[Transactional outbox]
  Outbox --> Kafka[Kafka domain events + DLT]
  Kafka --> Workers[Correlation / analysis / execution workers]
  Workers --> DB
  Workers --> AI[AIProvider / Ollama]
  Workers --> Redis[Redis execution leases]
  Workers --> Policy[Policy + bound approval + explicit dispatch]
  Policy --> K8s[Restricted LOCAL Kubernetes provider]
  K8s --> Verify[Prometheus verification]
  Verify --> DB
  API --> OTel[OpenTelemetry collector]
  API --> Metrics[Micrometer / Prometheus / Grafana]
```

The tested local real action was `incident-demo/demo-service: 1 → 2`; see
[recorded evidence](../phase6-first-real-execution/README.md). It is not a production deployment.
AWS resources below are architecture/configuration artifacts only.

## Design decisions and failure boundaries

The backend deploys as one Spring Boot application. Modules can share a database transaction
for a state transition, its audit record and its outgoing event. Scaling the backend also
scales its listeners and schedulers, so correctness cannot depend on a single JVM.

| Failure | Durable state | Recovery boundary |
| --- | --- | --- |
| Broker unavailable after ingestion | Alert and pending outbox row | [Dispatcher retries](events.md) without recreating the alert |
| Process exits after broker acknowledgement | Pending row may publish again | Consumer name and event ID identify a committed delivery |
| Model contradicts measured evidence | Grounding attempt and analysis status | [Grounding gate](ai-rag.md) blocks unsafe progression |
| Approval granted for a real plan | Approval bound to plan | [Explicit dispatch](remediation.md) remains a separate decision |

Follow the [incident lifecycle](incident-lifecycle.md) for the business flow and
[component map](components.md) for module ownership. The [AWS design](aws-deployment.md)
describes the deployment target separately from the local execution evidence.
