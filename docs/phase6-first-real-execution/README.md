# Single approved local operator execution

Execution `28792470-11b6-44cf-8de2-6b518efb3520`: **SUCCEEDED**. Source `OPERATOR_INITIATED_LOCAL_TEST`.

- Context: docker-desktop; endpoint https://127.0.0.1:50540.
- Identity: system:serviceaccount:incident-demo:incident-remediator.
- Target: incident-demo/demo-service; 1 → 2 replicas; both Ready.
- Approval renewed and approved through normal APIs, exact plan version 1 and deployment generation 1 validated before dispatch.
- Explicit application dispatch; no manual Kubernetes scale or second remediation.
- 30-second settling period after readiness, followed by full 30-second monitoring window.
- Verification window: 2026-09-18T18:23:04.597653Z through 18:23:34.597653Z.

| Required metric | Before | After | Threshold | Result |
|---|---:|---:|---:|---|
| http-error-rate (ratio) | 0 | 0 | 0.01 | PASSED |
| latency (seconds) | 0.0475 | 0.0475 | 0.5 | PASSED |
| cpu (ratio) | 0.036101593 | 0.044166911 | 0.85 | PASSED |
| memory (ratio) | 0.16818237 | 0.1802063 | 0.9 | PASSED |

CPU and memory use measured process utilization relative to configured limits. Every mandatory series covered both windows (7 samples per series). Optional Kafka lag and restart metrics remain INSUFFICIENT_DATA; they were not fabricated or made mandatory/optional during this test.

States: AWAITING_APPROVAL → APPROVED → EXECUTING → VERIFYING → SUCCEEDED. The incident reached RESOLVED. Rollback was not needed.

Audit and timeline records include approval.renewed, remediation.approved, remediation.dispatch.requested, remediation.control.executing, remediation.control.verifying, verification.completed, remediation.control.succeeded and incident.status.changed. See audit-final.json and incident-final.json.

Final control: REMEDIATION_ENABLED=false; emergencyStop=true; realExecutionEnabled=false; productionEnabled=false.

Persistent emergency stop succeeded. Initial restart wait timed out on exiting child process; confirmed process absent, restarted same immutable JAR with REMEDIATION_ENABLED=false and verified disabled API state. No additional remediation dispatched.

## Existing tested build results

No application code was modified for this execution, so the regression suites were not rerun. The previously verified deployed build results are: backend 199 passed, 1 optional live-AI test skipped (157 unit/test cases and 43 integration cases total); frontend 17 passed; Maven verify and frontend production build successful. Frontend retains its bundle-size warning.

Artifacts: preflight-immediately-before-dispatch.json, dispatch-request.json, execution-final.json, kubernetes-final.txt, control-final.json, audit-final.json, incident-final.json, execution-summary.json.
