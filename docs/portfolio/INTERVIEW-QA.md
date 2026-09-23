# Interview questions and answers

## Tell me about this project.

It is an evidence-grounded incident platform built with Spring Boot, React, Kafka and PostgreSQL. Local AI and pgvector memory assist diagnosis; policies, bound human approvals and explicit dispatch control Kubernetes actions.

## What problem does it solve?

It brings alert correlation, operational evidence, historical context, review and verification into one auditable workflow. It does not assume that an AI suggestion is safe to execute.

## Why did you build it?

To explore the difficult boundary between useful AI diagnosis and trustworthy infrastructure control, including what happens when evidence is missing or the model is wrong.

## Why Kafka?

It decouples ingestion/correlation/analysis workflows and supports replay. A transactional outbox/inbox bridges database changes and at-least-once delivery; Kafka alone does not provide exactly-once external remediation.

## Why PostgreSQL?

The domain needs transactions, constraints, durable execution/approval history and append-only audit. PostgreSQL is the source of truth even when Kafka or Redis is unavailable.

## Why pgvector?

It keeps incident memory and vectors beside relational metadata and supports semantic similarity without introducing a separate vector database for this MVP.

## How does RAG work?

The service embeds current incident context, filters top historical matches by similarity and supplies previous causes/resolutions separately from current alerts and measurements. Content hashes avoid unnecessary re-embedding.

## How do you prevent hallucinations?

I constrain structured output, validate evidence IDs/action targets and require per-metric assessment against a deterministic manifest. Contradictions trigger one corrective attempt, then fail safely. This reduces risk rather than proving arbitrary model text true.

## How does incident correlation work?

A practical configurable time window matches service, environment, severity/error family and correlation key to eligible open/investigating incidents. Database constraints prevent duplicate links.

## How do you prevent duplicate remediation?

An immutable plan and approval binding, PostgreSQL execution idempotency/write intent and a workload Redis lease work together. Ambiguous infrastructure writes are fenced for reconciliation rather than automatically retried.

## How does Kubernetes remediation work?

A Java Kubernetes client uses a restricted local service-account identity. Only controlled pod restart and bounded deployment scale are real operations. It captures state, waits for readiness, then checks actual monitoring evidence.

## Why human approval?

Confidence is not authorization. The approver reviews exact target, parameters, risk, revision, rollback and criteria. Approval does not dispatch; a separate operation rechecks all controls and the kill switch.

## How does rollback work?

For scale, capture the previous replicas, restore them on failed/insufficient verification if the revision remains safe, then verify rollback. Pod restart has no literal restoration; it escalates. The successful local scale test did not exercise a live rollback.

## How do you secure Kubernetes access?

No cluster-admin, wildcard RBAC, ambient kubeconfig fallback or shell execution. Namespace/workload bounds and negative privilege checks complement namespaced RBAC. The application production SA has no remediation rights.

## How would you deploy it to AWS?

Use ALB and private EKS workloads backed by RDS/pgvector, ElastiCache and MSK, with Secrets Manager CSI, workload identity, ECR, KMS and OTel monitoring. Helm/IAM/CI artifacts exist; no paid resources were created.

## How would you scale it?

Start with API replicas, measured Hikari budgets and Kafka partitions/consumer lag, then optimize indexed queries and vector retrieval. Outbox ordering and worker contention require measurement before claiming linear scaling.

## What was the hardest technical problem?

The model contradicted supplied memory evidence, and approval initially coupled review with execution. Deterministic grounding and explicit approval/dispatch separation turned these into testable safety invariants.

## What would you improve next?

Finish real enterprise IdP onboarding, continuously patch/scanner-gate dependencies, validate Helm in an approved staging environment, rehearse DR and failure/rollback scenarios, and add measured concurrency controls. Production execution requires another security design review.
