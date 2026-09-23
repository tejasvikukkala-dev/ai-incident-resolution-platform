# Approval renewed and recorded — execution disabled

Source **OPERATOR_INITIATED_LOCAL_TEST**. No Kubernetes workload or RBAC mutation. No execution dispatch. The existing immutable plan and idempotency key are retained; previous AI NO_ACTION / 0.30 / DENY evidence is unchanged.

| Field | Recorded result |
|---|---|
| Plan | `f5dcf9ee-774c-4690-b783-bb4e55dd1792` |
| Plan version | `1` |
| Approval | `a88efd40-924d-4402-b4b7-cc4f1d64b731` |
| Status | **APPROVED** |
| Actor | `devadmin` (`fe851f46-9696-407f-8262-dc48ca5e3a26`) |
| Approval time | `2026-09-18T14:12:31.650464-04:00` |
| Binding | `fc8726a77b3fb5e3476a486f779c7f8d441c68fa39464242391d51cf4d192bf6` |
| Binding validation | Matches current immutable plan and target |
| Approval policy | **ALLOW** |
| Execution policy | **DENY — KILL_SWITCH_DISABLED** |
| Readiness | `APPROVED_EXECUTION_BLOCKED` |
| Kill switch | **REMEDIATION_ENABLED=false; emergency stop=true** |
| Dispatch | None; due_at, dispatch_requested_at, execution_id and operation_started_at remain null |
| Approval expiry | `2026-09-18T18:16:40.353917Z` |
| Idempotency key | `7f1ae982-18a0-4a37-a4e2-3b0585af7e51` |

Current Kubernetes context `docker-desktop`, endpoint `https://127.0.0.1:50540`, identity `system:serviceaccount:incident-demo:incident-remediator`. Target `incident-demo/demo-service`: **1 desired / 1 available**, requested **2**. UID `34d8085f-1cde-4a8f-aede-49433f669ff4`; generation `1`. Deployment UID/generation identify the approved workload revision; volatile API resourceVersion is recorded in the snapshot. The restricted Java client is used for reads; there is no administrator credential fallback in the application.

Rollback: Restore captured replicas only if workload revision is unchanged; verify rollback with Prometheus. The step retains SCALE_DEPLOYMENT back to 1. Actual pre-execution state capture, locking, Kubernetes operation and post-execution verification have not run.

## Workflow

1. `POST /api/v1/approvals/{id}/renew`: authenticated human re-review of the same unchanged, undispatched plan; preserves the prior decision/binding in append-only history and issues a fresh pending binding. Does not approve or dispatch.
2. `POST /api/v1/approvals/{id}/approve`: explicit confirmation of that binding, actor, timestamp and comments. Works while real remediation is disabled. Does not queue real execution; Kafka approval events are informational for controlled Kubernetes plans.
3. `POST /api/v1/controlled-executions/{id}/dispatch`: a separate administrator operation with bound idempotency key, confirmation hash and comments. Requires valid approval, enabled execution, current policy/identity/target/revision, allowlists/bounds, monitoring prerequisites and Redis ownership. It creates the durable dispatch intent; the worker rechecks under its execution lock before any operation. **This endpoint was not called.**

The UI separates Review → Approve → Ready for Execution → Execute. It allows approval while disabled and requires a separate execution confirmation; Execute remains disabled now. Prior Phase 2 simulated-only event processing remains separate from the controlled Kubernetes dispatcher.

Binding format 2 includes plan ID/version, source, context/environment, target, action, parameters, deployment UID/generation, restricted identity, idempotency key, rollback/steps, configured verification criteria, bounds and allowlists, and approval expiry. Changed bound values invalidate approval; renewal cannot silently adopt changed immutable plan contents or changed deployment generation. Legacy bindings require an explicit audited renewal before approval/dispatch. Expired approvals must be renewed/reapproved; expiration is not automatically extended.

V9 (`V9__separate_approval_and_dispatch.sql`) adds binding-version/plan-version and explicit-dispatch fields plus append-only `approval_review_history`. Applied V1–V8 files remain unchanged. Approval renewal and decisions ran through ApprovalService, not manual SQL.

## Monitoring baseline

| Metric | Value | Unit | Threshold | Status |
|---|---:|---|---:|---|
| http-error-rate | 0.0 | ratio | 0.01 | HEALTHY |
| latency | 0.0475 | seconds | 0.5 | HEALTHY |
| pod-restarts | None | count | 0.0 | INSUFFICIENT_DATA |
| cpu | 0.04074506666665911 | ratio | 0.85 | HEALTHY |
| memory | 0.168182373046875 | ratio | 0.9 | HEALTHY |
| kafka-lag | None | records | 1000.0 | INSUFFICIENT_DATA |

Missing optional metrics remain explicitly unavailable. All required monitoring checks were present. Execution verification retains the configured 30-second settling and complete 30-second observation window; missing evidence never passes.

Source changes: [changed-files.txt](changed-files.txt).

## Validation and evidence

Backend: {'surefire-reports': {'tests': 157, 'failures': 0, 'errors': 0, 'skipped': 1}, 'failsafe-reports': {'tests': 43, 'failures': 0, 'errors': 0, 'skipped': 0}}. Frontend: **17 passed**, production build passed (existing chunk-size warning). Normal tests used mocked Kubernetes; no live mutation tests were run.

The operator plan/step fingerprints and all original AI record fields match before/after. New V9 control columns are excluded from the legacy-row comparison because they are additive schema fields. Prior approval snapshots and original gate reports were retained; renewal details are in [renewed.json](renewed.json), [approved.json](approved.json), [review-final.json](review-final.json), and [approval-audit.json](approval-audit.json).

**Stopped before enabling execution. Approval does not authorize automatic dispatch.**
