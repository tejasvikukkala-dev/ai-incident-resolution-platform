# Prepared operator local test — NOT EXECUTED

Source: **OPERATOR_INITIATED_LOCAL_TEST**. This is an operator-authored execution-subsystem test on a healthy local workload. It is not an AI recommendation or evidence that scaling is needed. The prior NO_ACTION / 0.30 / DENY result is unchanged.

- Incident: `a5d4668f-2b2d-4255-b828-4b089f611ab7` ([local UI](http://localhost:5173/incidents/a5d4668f-2b2d-4255-b828-4b089f611ab7)).
- Plan: `f5dcf9ee-774c-4690-b783-bb4e55dd1792`; MEDIUM risk.
- Approval: `a88efd40-924d-4402-b4b7-cc4f1d64b731`; **PENDING, not approved**.
- Policy: **DENY**, reasons: `KILL_SWITCH_DISABLED`.
- AI recommendation/confidence: **not applicable**. AI-origin plans retain the existing minimum confidence of 0.50; a client-supplied source label cannot exempt them.
- Context: `docker-desktop`; endpoint `https://127.0.0.1:50540`.
- Kubernetes identity: `system:serviceaccount:incident-demo:incident-remediator`. Java loads only the restricted kubeconfig; no administrator fallback.
- Target: `incident-demo/demo-service`.
- Current desired/available replicas: **1/1**; requested replicas **2**.
- Deployment UID: `34d8085f-1cde-4a8f-aede-49433f669ff4`; generation **1**; resource version `11630`.
- Allowlisted namespace, deployment and service: incident-demo / demo-service / demo-service. Bounds 1–5; delta 1 ≤ maximum 2. Checks passed at preparation.
- Idempotency key: `7f1ae982-18a0-4a37-a4e2-3b0585af7e51`. Included in the operator approval binding.
- Redis lock key: `remediation:workload:docker-desktop:incident-demo:demo-service`; **not acquired**, because execution has not started. TTL/owner validation and PostgreSQL fence remain authoritative in the executor.
- Binding hash: `3d04118fb4fdc07949150bac556353d72ed75e81b2e39ef4a948a39c0ac590e9`.
- Approval binding expires: `2026-09-17T18:51:26.930147Z`. No automatic renewal or approval; a fresh review is needed if expired or target/parameters change.
- Configuration: **REMEDIATION_ENABLED=false**; persistent emergency stop **true**; realExecutionEnabled **false**.

## Snapshot and monitoring

The persisted planning snapshot is in [execution-review.json](execution-review.json). One owned pod is Ready: `demo-service-58d4d9b6db-tksjr`. Actual executor `preSnapshot`, `executionId`, and operation-start timestamp are null. The executor must capture and persist fresh Kubernetes state and monitoring evidence under the lock immediately before any approved operation; preparation does not pretend that step has run.

Prometheus target `kubernetes-demo-service` was **UP** at `2026-09-17T18:46:23.066819+00:00`. Baseline is the maximum observed over the complete 30-second window:

| Required check | Observed value | Unchanged threshold |
|---|---:|---:|
| http-error-rate | 0 | ≤ 0.01 |
| latency | 0.0475 | ≤ 0.5 |
| cpu | 0.044461036 | ≤ 0.85 |
| memory | 0.16830444 | ≤ 0.9 |

Error, CPU and memory values are ratios; latency is seconds. CPU is process usage relative to the pod CPU limit; memory is process resident memory relative to its memory limit. These are not node-wide metrics. Full queries, timestamps and samples: [baseline.json](baseline.json).

Verification uses Prometheus only: readiness, 30-second settling interval, then a complete 30-second window with seven samples for each required check. Missing or incomplete evidence means INSUFFICIENT_DATA, never success. Only PASSED permits resolution. Optional unsupported metrics are not represented as observed.

Rollback: if post-scale verification fails or is insufficient, restore the captured **1 replica**, guarded by workload identity/revision, wait for readiness, and verify rollback with Prometheus. Failure or insufficient rollback evidence escalates/retains the safety fence; it is never reported as successful resolution.

Changed files: [changed-files.txt](changed-files.txt).

## Implementation and tests

Admin-only `POST /api/v1/operator-tests/scale` creates a fresh incident, server-owned origin registry, fixed local scale target, plan and pending approval in one transaction. V8 adds `operator_local_tests`; V1–V7 are unchanged. It reuses the existing policy, approval binding, idempotency, locking, snapshots, Java Kubernetes provider, monitoring and rollback path. Source appears in incident/remediation/approval views and audit metadata. Operator tests cannot request AI analysis and are excluded from causal incident knowledge.

The dev account was previously authenticated only in memory and had no persisted audit identity. The explicit workflow records only that already-authenticated configured dev administrator, with no password and no role grants; unconfigured principals and inactive identities fail closed. This does not approve a remediation.

Backend suite: {'tests': 155, 'failures': 0, 'errors': 0, 'skipped': 1} (unit); {'tests': 30, 'failures': 0, 'errors': 0, 'skipped': 0} (integration). Frontend: 14 passed; production build passed. Kubernetes mutation tests use mocks, including operator approval, idempotency tampering, verification and rollback. No real scale or restart was tested.

Evidence preservation: 35 existing migration/demo files retain their hashes. Database fingerprints for all three prior AI incidents, RCA/jobs, grounding attempts, plans, approvals, controls, timeline and audit rows match before/after exactly. See [preserved-records-after.json](preserved-records-after.json).

Preparation script: `scripts/phase6-prepare-operator-test.py`, requiring API_USER/API_PASSWORD. It reuses the persisted request UUID; it contains no approval, enable, scale or restart calls. The rejected first preparation is retained in `last-api-error.json`.

**Stopped at the execution gate. No approval or real remediation has been performed.**
