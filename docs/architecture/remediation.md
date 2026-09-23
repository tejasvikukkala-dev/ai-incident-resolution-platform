# Controlled remediation

```mermaid
sequenceDiagram
  participant O as Operator
  participant A as Approval API
  participant D as Explicit dispatch
  participant P as Policy / database
  participant K as Restricted K8s provider
  participant V as Prometheus
  O->>A: Approve exact plan + binding
  A->>P: Persist actor/time/version/expiry + audit
  Note over A,D: Approval never enqueues real work; kill switch may remain off
  O->>D: Execute key + current binding
  D->>P: Check approval, kill switch, revision, identity, bounds, evidence, lease
  P->>K: Durable intent + snapshot, then API action
  K->>P: Readiness + result
  P->>V: Settle 30s, observe complete 30s window
  alt all mandatory evidence passes
    V->>P: SUCCEEDED / incident RESOLVED
  else failed or missing evidence
    P->>K: Restore captured scale if revision safe
    K->>V: Verify rollback
    V->>P: ROLLED_BACK or ROLLBACK_FAILED; incident escalated
  end
```

SCALE_DEPLOYMENT and controlled RESTART_POD are the only real implemented actions. All other allowlisted action
names are non-executable/simulated. Restart has no literal pod rollback; failure escalates. Redis owner-token
leases have TTL and compare-and-release; PostgreSQL intent/fencing remains authoritative after crashes.
An uncertain Kubernetes write is not automatically replayed. Approval binds plan/version/source/context,
parameters, deployment UID/generation, identity, idempotency, rollback and criteria. Expiry requires audited renewal.

The real provider rejects non-docker-desktop/non-loopback endpoints, ambient admin credentials and dangerous
RBAC. Phase 7 does not loosen this to EKS. Production config, chart and policy remain execution-disabled.
A future production executor should be a separately isolated trust boundary, not an expanded application SA.
