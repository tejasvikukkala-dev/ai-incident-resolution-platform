# Project story

## Problem

Incident response involves more than detecting a threshold breach. Engineers must correlate alerts, inspect
changes and dependencies, establish a plausible cause, find safe remediation and prove recovery. Evidence is
fragmented, incidents recur, and a fast but unjustified action can make an outage worse.

## Existing gap

Monitoring tools surface signals, but diagnosis and authorized execution still require substantial engineering
judgment. A language model can summarize symptoms, yet its confidence is not evidence or permission.

## Solution

I designed and implemented a Spring Boot / React incident platform with Kafka-driven correlation, PostgreSQL
state, local Ollama analysis, pgvector incident memory and a policy-controlled remediation workflow. RAG supplies
similar historical cases while preserving a clear boundary between current measurements and historical context.
The system supports operational evidence, deployment changes, approval, explicit execution, verification and audit.

## Major technical challenges

- Correlation and duplicate deliveries: time-window rules, database uniqueness, transactional outbox/inbox and
  persistent execution keys keep retries from creating duplicate associations or infrastructure operations.
- AI grounding: a real model called supplied memory measurements unavailable. I introduced a deterministic
  evidence manifest, per-metric assessment validation and a single corrective retry without confidence inflation.
- RAG: historical similarities are useful hypotheses, not proof; model/dimension/content tracking prevents mixing
  embeddings and avoids recomputing unchanged knowledge.
- Authorization: approval is separate from execution. Renewed approvals bind exact immutable plan content and
  deployment revision; the kill switch controls execution, not human review.
- Kubernetes least privilege: Java API client, restricted local service account, namespace/workload bounds,
  identity verification, no ambient admin fallback, no shell or AI-generated commands.
- Concurrency and uncertainty: Redis owner leases coordinate work while PostgreSQL intent/fences prevent blind
  replay after an ambiguous write. Verification requires complete Prometheus evidence; scale rollback restores
  captured replicas when safe, while restart failure escalates instead of pretending a rollback exists.

## Demonstrated result

A controlled local Docker Desktop Kubernetes operator test scaled demo-service from one to two replicas through
policy, human approval, explicit dispatch and restricted API access. Both replicas became Ready; the complete
monitoring window passed and the incident resolved. Execution was disabled afterward. The separate AI
NO_ACTION / 0.30 / DENY result remains intact. This is a local demonstration, not production usage or measured
enterprise MTTR improvement.

## Key differentiator

**Evidence → AI → Grounding → Policy → Human Approval → Execution → Verification.**

The AI does not directly control infrastructure. Production-readiness artifacts include profiles, OIDC/PKCE,
Helm, gated CI, AWS architecture and DR guidance, but AWS deployment and production remediation remain future work.
