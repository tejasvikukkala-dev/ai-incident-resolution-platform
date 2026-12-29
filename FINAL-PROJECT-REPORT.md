# Final Project Report

## Executive summary

The project is an AI-assisted incident resolution platform with a complete local incident workflow, operational
monitoring evidence, historical memory and a controlled Kubernetes execution subsystem. Phase 7 adds production
configuration, security/authentication integration, container and Helm packaging, gated CI, AWS architecture,
resilience/DR procedures and portfolio material. It is **production-architecture preparation**, not a claim of
production deployment, certification or autonomous operational safety.

No paid AWS resources were created, no external cluster was accessed and no real Kubernetes remediation was
performed during Phase 7. Applied Flyway migrations V1–V9 remain unchanged. Execution stays disabled by default.

Phase 8 isolates Kafka delivery retries by aggregate, requires current evidence in AI citations,
and gives diagnostic code a read-only view of execution history. The release workflow checks
Helm configuration before image publication. Human approval and explicit dispatch remain separate.

## Architecture and features

Spring Boot contains modular REST, incident, correlation, analysis, knowledge, approval, execution and audit
components. React/TypeScript/Material UI/TanStack Query provides the operations dashboard. Kafka connects
asynchronous workflows; PostgreSQL is authoritative; Redis coordinates short-lived execution leases.

Features include alert validation/deduplication, correlated incidents, lifecycle/assignment/timeline, local AI RCA,
structured evidence grounding, semantic similar incidents, deployment/dependency context, draft runbooks,
postmortems, human approval/renewal, separate explicit dispatch, real local Java Kubernetes API scale/restart,
monitoring verification, scale rollback, health and audit views.

[Architecture overview](docs/architecture/system-overview.md) · [Components](docs/architecture/components.md) ·
[Complete lifecycle](docs/architecture/incident-lifecycle.md).

## Technology and database architecture

Java 17 / Spring Boot 3.5.16, Spring Security OIDC, JPA/Hibernate, Flyway with PostgreSQL database module,
PostgreSQL 16 + pgvector, Kafka, Redis, React 19, Vite/TypeScript, local Ollama/Qwen3 4B Instruct/nomic-embed-text,
Prometheus/Grafana/OpenTelemetry, Fabric8 Java Kubernetes client, Docker, Helm and GitHub Actions.

The relational schema includes identities/services, alerts/incidents/associations/timeline, analyses/RCA,
remediation plans/steps, approvals/history, execution records/controls, audit, outbox/inbox, knowledge/vectors,
generated documents, AI telemetry/grounding attempts, deployment/dependency data and operator-test provenance.
Production startup validates schema only; reviewed additive migrations run separately. Backups must preserve
vectors, schema history, deduplication and execution fences together. V10 adds a partial index over pending outbox rows by aggregate and sequence.
Review the index build lock budget before rollout. [Database and DR](docs/operations/DATABASE-AND-DR.md).

## Kafka architecture

One domain-events topic and its DLT carry strongly typed event envelopes. Outbox transactions protect event
publication; inbox/database constraints handle duplicate deliveries. Producers use acks=all/idempotence; consumer
retries are bounded before DLT. Production topic auto-creation is disabled, with configurable partition/replica
counts and external MSK TLS/SCRAM configuration. The dispatcher locks one pending row per transaction.
A delayed event fences its own aggregate while other aggregates remain eligible. Retry delays use
exponential backoff with jitter and a five-minute ceiling. Consumers can still see duplicates.
[Event design](docs/architecture/events.md).

## AI / RAG and safety

Current evidence is separated from retrieved history and temporal deployment changes. The model must acknowledge
an authoritative per-metric manifest. Contradictions yield GROUNDING_FAILED, preserve raw debugging/audit evidence,
and permit at most one corrective retry without confidence inflation. Invalid results cannot proceed to approval.
Embeddings are content-hashed and dimension/model-aware. Only approved runbooks become trusted knowledge.

The LLM has no Kubernetes credentials or execution capability. Recommendations map to allowlisted action types;
policy, exact human approval and explicit dispatch authorize actions. Missing monitoring evidence is not success.
Hosted AI provider configuration contracts are documented; only Ollama runtime adapters are implemented.
[AI/RAG](docs/architecture/ai-rag.md) · [Security](docs/architecture/security.md).

## Controlled local Kubernetes result

The verified Phase 6 operation was **`demo-service: 1 → 2 replicas`**, specifically the local
`docker-desktop / incident-demo/demo-service` target under `incident-remediator`.
Execution `28792470-11b6-44cf-8de2-6b518efb3520` was explicitly **OPERATOR_INITIATED_LOCAL_TEST**.
Both replicas became Ready; a 30-second settling interval and complete 30-second Prometheus observation window
passed all mandatory checks. The incident resolved and the kill switch was restored disabled. No rollback was
needed. It was not AI-selected remediation, not production, and does not prove a live rollback was exercised.
The independent grounded AI NO_ACTION / 0.30 / DENY result remains preserved.
[Actual execution evidence](docs/phase6-first-real-execution/README.md).

The production application chart grants no remediation RBAC. The current client intentionally rejects non-local
contexts and admin/default credentials. Any future EKS executor needs a separate explicit security/identity review.

## Observability

Micrometer request/JVM/pool/workflow metrics, OTel correlation propagation, Prometheus operational evidence,
Grafana dashboards and timeline/audit establish diagnosis and verification provenance. Evidence includes units,
window, source, threshold and availability. CPU/memory in the demo are process-to-limit ratios, not node metrics.
Production collector/CloudWatch/compatible Prometheus integration is a documented target.
[Observability](docs/architecture/observability.md).

## Testing and packaging

### Phase 8 local verification

**233 backend tests and 19 frontend tests passed.** Maven verified a fresh copy of the source
with the integration profile. The [recorded results](docs/phase8/test-results.json) summarize
the Surefire, Failsafe and Vitest reports.

| Suite | Passed | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Backend unit and web | 188 | 0 | 0 | 1 |
| Foundation integration | 15 | 0 | 0 | 0 |
| Controlled remediation integration | 29 | 0 | 0 | 0 |
| Outbox ordering and inbox rollback integration | 1 | 0 | 0 | 0 |
| Frontend | 19 | 0 | 0 | 0 |
| **Total** | **252** | **0** | **0** | **1** |

The optional live AI test was the only skip. The integration suite used disposable PostgreSQL
with pgvector, Kafka and Redis. Flyway applied V1–V10. The new outbox test verified that a delayed
event blocks its own aggregate while another can proceed, and that a rolled-back inbox insert
allows redelivery. The controlled execution tests mocked the Kubernetes provider.

Both builds passed. Vite reported a chunk above 500 kB after minification. The frontend count
covers Vitest. Browser scenarios and live model accuracy were outside this run.
Docker Compose configuration passed for all profiles. Helm 3.17.3 passed strict lint, default
and internal HTTPS ingress rendering, a combined CSI and ingress render, and negative override
checks. No cloud resources or real Kubernetes actions were used.

### Historical baseline and release limits

[Phase 7](docs/phase7/test-results.json) recorded 219 backend passes and 19 frontend passes.
Phase 8 added 13 passing unit and web cases and one passing integration case.
The [performance baseline](docs/phase7/performance-baseline.json), image builds, image scans and
npm audit are historical. Repeat security checks against release artifacts before publication.
See the [Phase 7 security review](docs/phase7/QUALITY-REVIEW.md) for previous findings.

## AWS, CI/CD and secrets

The AWS target uses ALB/ACM, private EKS, RDS/pgvector, ElastiCache, MSK, Secrets Manager/CSI, ECR, KMS and telemetry
services. S3 is a future artifact/archive feature. IAM templates separate application-secret, publishing and
monitoring permissions; no long-lived AWS keys are embedded. Normal application identity never inherits
remediation permissions. Existing Secret/configtree is available without AWS.

CI runs tests/builds/audits, Helm/integrity checks and container scans; pinned actions and protected manual
release environments gate optional image publication. The deployment gate creates a review bundle only, with no
AWS apply or cluster deployment. Environment reviewer configuration is an external repository-admin prerequisite.
[Deployment design](docs/architecture/aws-deployment.md) · [AWS artifacts](deploy/aws/README.md) ·
[Production instructions](docs/operations/PRODUCTION-SETUP.md).

## Documentation and portfolio

[10–15 minute demo](docs/demo/DEMO-GUIDE.md), [project story](docs/portfolio/PROJECT-STORY.md),
[interview Q&A](docs/portfolio/INTERVIEW-QA.md), [resume bullets](docs/portfolio/RESUME-BULLETS.md),
[authentic screenshots](docs/screenshots/README.md), architecture diagrams and operational/DR guidance are included.
No production adoption, MTTR savings or business performance claims are fabricated.

## Limitations and future enhancements

- Real enterprise IdP, account onboarding, AWS services/CSI and EKS deployment require staging validation.
- Hosted AI adapters are not implemented; model performance and evidence quality still constrain RCA usefulness.
- Production remediation is disabled and the real provider remains intentionally local-only.
- Live rollback/chaos/DR exercises and sustained capacity testing remain future validation; mocks do not replace them.
- Network/WAF/rate policies, identity lifecycle, rotation and retention must be tailored to the deployment.
- Outbox retry age, queue pressure and long-running AI work need operational limits and measured scaling.
- Scanner results and image/action digests require continuous review; no vulnerability suppressions were added.
- OIDC tokens are memory-only with explicit reauthentication; silent renewal/IdP-wide logout are not implemented.
- Existing screenshots are historical captures and the frontend retains a bundle-size warning.
- Run a full-history secret scan before public release. Working-tree checks cover only current files.

The [Phase 7 file manifest](docs/phase7/FILES-CHANGED.md) covers the previous release.
