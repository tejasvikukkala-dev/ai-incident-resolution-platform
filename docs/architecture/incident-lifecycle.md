# Complete incident flow

```mermaid
flowchart TD
  M[Monitoring] --> A[Alert validation and persistence]
  A --> K[Transactional outbox → Kafka]
  K --> C[Correlation]
  C --> I[Incident + timeline]
  I --> E[Operational evidence + deployment changes + dependencies]
  E --> H[Historical incident search]
  H --> R[RAG context: current evidence separate from history]
  R --> AI[AI RCA]
  AI --> G{Grounding validator}
  G -->|Contradiction| Retry[One corrective attempt; no confidence increase]
  Retry --> G
  G -->|Second failure| F[GROUNDING_FAILED; no approval]
  G -->|Valid| Plan[Remediation recommendation]
  Plan --> P{Policy engine}
  P -->|DENY| Audit[Audit preserved]
  P -->|REQUIRE_APPROVAL| Approve[Human approval bound to immutable plan]
  Approve --> Ready[Ready for execution]
  Ready --> Dispatch[Explicit Execute + all safety checks]
  Dispatch --> Provider[Restricted Kubernetes API provider]
  Provider --> Verify{Monitoring verification}
  Verify -->|PASSED| Success[SUCCEEDED → RESOLVED]
  Verify -->|FAILED or INSUFFICIENT_DATA| Rollback[Scale rollback / restart escalation]
  Rollback --> RV[Rollback readiness and monitoring verification]
  RV --> Escalate[Incident remains FAILED / operator review]
  Success --> Memory[Knowledge capture for eligible incidents]
```

The retry arrow is bounded to one corrective attempt, never an indefinite loop. Operator test incidents are
explicitly labeled and excluded from AI analysis/knowledge learning: do not teach the model a fabricated cause.
The original AI `NO_ACTION / 0.30 / DENY` result is preserved. The separate operator test validates execution
mechanics without claiming AI diagnosed capacity pressure. Incident transitions are enforced by the existing
lifecycle service, not inferred from UI navigation.
