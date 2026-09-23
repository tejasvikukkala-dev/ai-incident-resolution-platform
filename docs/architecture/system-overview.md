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
