# AI-Powered Incident Resolution Platform

A Spring Boot and React application that groups alerts into incidents, checks AI-generated diagnoses
against operational evidence, and lets operators review and verify a proposed fix.

[Dashboard](#screenshots) · [Run locally](#local-setup) · [Design decisions](docs/architecture/system-overview.md) · [Tests](#tests-and-packaging) · [AWS target](#production-readiness-and-aws)

## A two-minute code tour

| Engineering question | Where to look |
| --- | --- |
| How does an alert become an incident after a broker outage? | [Delivery guarantees](docs/architecture/events.md) and [correlation](src/main/java/com/incidentresolution/correlation/service/CorrelationServiceImpl.java) |
| What happens when the model contradicts telemetry? | [Evidence checks](src/main/java/com/incidentresolution/ai/service/RcaValidator.java) and [grounding tests](src/test/java/com/incidentresolution/EvidenceGroundingTest.java) |
| Can approval alone change a workload? | [Execution controls](docs/architecture/remediation.md) and [recorded local run](docs/phase6-first-real-execution/README.md) |

**Deployment status** — Local demonstration with simulated remediation by default. AWS deployment is a design and packaging target.

## What is implemented

- Alert validation, normalization, source-scoped deduplication and time-window incident correlation.
- Kafka transactional outbox/inbox processing, incident lifecycle, assignments and append-only audit/timeline.
- Local AI RCA, deterministic evidence manifests, structured grounding checks and one bounded corrective retry.
- pgvector similarity search, historical incident RAG, draft runbooks and postmortems.
- Operational Prometheus evidence, deployment correlation, dependency context, Grafana and OpenTelemetry.
- Immutable plans, policy decisions, expiring/renewable human approval and **separate explicit execution dispatch**.
- Restricted local Kubernetes scaling/pod restart, replica bounds, distributed leases, snapshots and monitored rollback.
- React operations dashboard and configurable enterprise OIDC/PKCE authentication alongside local Basic auth.
- Production profiles, non-root images, Helm packaging, gated CI and AWS architecture/DR artifacts.

A **controlled local operator test** scaled `incident-demo/demo-service` from **1 → 2 Ready replicas**, passed
complete Prometheus verification and resolved the incident. The kill switch was restored off. This was not an AI
remediation or production deployment. The separate AI `NO_ACTION / 0.30 / DENY` result remains preserved.
[Verified local execution](docs/phase6-first-real-execution/README.md).

## Architecture

```mermaid
flowchart LR
  Monitoring --> Alerts[Alert ingestion]
  Alerts --> Kafka[Outbox / Kafka / correlation]
  Kafka --> Incident[Incident + evidence]
  Incident --> RAG[pgvector historical context]
  RAG --> AI[AIProvider / grounded RCA]
  AI --> Policy[Allowlisted plan + policy]
  Policy --> Approval[Bound human approval]
  Approval --> Execute[Explicit dispatch + kill switch]
  Execute --> K8s[Restricted local Kubernetes API]
  K8s --> Verify[Prometheus verification]
  Verify --> Outcome[Resolve or rollback / escalate]
  Outcome --> Audit[Audit + eligible incident memory]
```

[Architecture documents](docs/architecture/system-overview.md) · [Full incident flow](docs/architecture/incident-lifecycle.md) ·
[AWS target design](docs/architecture/aws-deployment.md) · [Safety architecture](docs/architecture/remediation.md).

## Technology

Java 17, Spring Boot 3.5, Spring Security/OAuth2, JPA/Hibernate, Flyway, Kafka, Redis, PostgreSQL 16/pgvector;
React 19, TypeScript, Vite, Material UI, TanStack Query; Ollama Qwen3 4B Instruct and nomic-embed-text;
Prometheus, Grafana, OpenTelemetry/Tempo; Fabric8 Java Kubernetes client; Docker Compose, Helm and GitHub Actions.
Dependencies are scanned before release; this is not a claim of production certification.

## Screenshots

![Recorded operations dashboard](docs/screenshots/dashboard.png)

[Authentic screenshot index](docs/screenshots/README.md) includes incident/RCA, approvals, audit, health, operational
evidence and Grafana. Captures are from earlier local phases; missing later screens are explicitly identified.

## Prerequisites

- JDK 17, Docker Desktop/compatible Docker engine, Node 22.12+ and npm, Python 3.
- Maven wrapper is included. Integration tests use disposable PostgreSQL/Redis/Kafka containers.
- Ollama with the chosen models for live AI; normal automated tests mock AI.
- Kubernetes is optional for normal development. No cloud account is required.

## Local setup

For a **fresh** local environment:

```sh
python3 scripts/phase7/init-local-env.py
set -a
. ./.env
set +a
python3 scripts/setup-observability.py
docker compose up -d
./mvnw -B -ntp package
java -jar target/incident-resolution-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

The initializer creates random DB/dev passwords in ignored mode-0600 `.env` and refuses overwrite. For an existing
PostgreSQL volume, keep its actual password and perform any rotation deliberately; generating a different password
does not update an existing database. Never delete volumes to resolve a credential mismatch.
Java/Maven do not automatically read `.env`; export it as above. Compose reads it automatically.

In a second terminal:

```sh
cd frontend
npm ci --ignore-scripts
npm run dev
```

Open `http://127.0.0.1:5173`. Use DEV_USERNAME/DEV_PASSWORD from your private environment.
Local backend: `http://127.0.0.1:8080`; health: `/actuator/health`; API documentation: `/swagger-ui/index.html`.
Swagger/API writes still require the current CSRF token; the frontend automatically refreshes it before Basic-auth mutations.

For operational evidence, export `.env` and run `python3 scripts/run-observed-backend.py` instead of the ordinary
Java command. It loads private metrics credentials and enables Prometheus evidence/verification. Do not run two
backends on the same port. Grafana is at `http://127.0.0.1:3000`; its generated password remains in ignored `.local`.

## Ollama

Use an existing local Ollama installation and confirm models with `ollama list`. Model downloads are optional,
substantial downloads and should be approved for the machine before running:

```sh
ollama pull qwen3:4b-instruct
ollama pull nomic-embed-text:v1.5
```

Configure AI_PROVIDER, AI_MODEL, OLLAMA_BASE_URL, EMBEDDING_MODEL and EMBEDDING_DIMENSIONS in the backend environment.
Only Ollama adapters are implemented today. Hosted-provider secret/configuration contracts are documented but
OpenAI/Anthropic/Gemini adapters remain future work. Never set backend/provider credentials in VITE_*.

## Safety and Kubernetes demo

Default: `REMEDIATION_PROVIDER=simulated`, `REMEDIATION_ENABLED=false`. Production profile independently rejects
real remediation. Existing local execution requires the restricted identity, validated docker-desktop endpoint,
allowlisted target, valid approval, explicit dispatch, Redis lease, durable idempotency and complete monitoring.
No application shells out to kubectl. Normal application Helm identity has no remediation RBAC.

[Demo guide](docs/demo/DEMO-GUIDE.md) explains a 10–15 minute presentation and the preserved refusal scenario.
This phase does not authorize another real Kubernetes action. Review the recorded 1→2 result instead of replaying
old plans or bypassing current replicas/revision/expiry.

## Tests and packaging

```sh
./mvnw -B -ntp -Pintegration verify
(cd frontend && npm test && npm run build)
python3 scripts/phase7/check-packaging.py
sh scripts/phase7/performance.sh
sh scripts/check-cloud-chart.sh
```

**Phase 8 local verification** — [233 backend tests passed](docs/phase8/test-results.json)
(188 unit and web tests, 45 Docker integration tests). The optional live AI test was skipped.
All 19 frontend tests passed. Both builds succeeded, with zero test failures or errors.
Docker Compose configuration and offline Helm 3.17.3 checks passed, including CSI and HTTPS ingress rendering.

See [AI evaluation](docs/architecture/ai-rag.md#offline-evaluation),
[Kafka outage triage](docs/architecture/events.md#outage-triage) and [V10 rollout](docs/operations/DATABASE-AND-DR.md).
The [Phase 7 baseline](docs/phase7/test-results.json) recorded 219 backend and 19 frontend passes.
The [performance baseline](docs/phase7/performance-baseline.json) and container scans are also from Phase 7.
See the [final report](FINAL-PROJECT-REPORT.md) for remaining release checks.

## Production readiness and AWS

[Offline AWS rehearsal](deploy/aws/offline-review.md) · [Production setup](docs/operations/PRODUCTION-SETUP.md), [Helm chart](deploy/helm/incident-platform/README.md),
[AWS/IAM/secrets artifacts](deploy/aws/README.md), [CI/security gates](docs/operations/SECURITY-AND-CI.md),
[database/DR](docs/operations/DATABASE-AND-DR.md), [messaging/resilience](docs/operations/MESSAGING-CACHE-RESILIENCE.md).

Prod requires external secrets, verified dependency TLS, OIDC issuer/audience and pre-applied schema. Images run
non-root with read-only-compatible runtime filesystems. CI builds/tests/scans; manual protected environments gate
publication/review. No AWS provisioning or production deployment is performed. Kubernetes, IdP and cloud
prerequisites must be independently reviewed before deployment.

## Project phases and roadmap

1. Foundation/schema/local infrastructure.
2. Core incident workflow and simulation.
3. AI/RAG/incident memory.
4. Operations frontend and verification abstraction.
5. Operational evidence, deployment context and observability.
6. Controlled local Kubernetes execution, grounding and approval/dispatch safety improvements.
7. Production architecture, packaging, security configuration, regression and portfolio documentation.
8. Per-aggregate outbox retries, AI evidence checks, execution boundary tests and offline chart validation.

Remaining work: fresh vulnerability remediation/release scans, enterprise onboarding and real IdP validation,
approved cloud staging/restore rehearsals, hosted AI adapters, measured capacity tuning, network/rate-limit policy,
and a separately reviewed production executor identity boundary. No production auto-remediation is enabled.

[Project story](docs/portfolio/PROJECT-STORY.md) · [Interview Q&A](docs/portfolio/INTERVIEW-QA.md) ·
[Resume material](docs/portfolio/RESUME-BULLETS.md) · [Final project report](FINAL-PROJECT-REPORT.md).
