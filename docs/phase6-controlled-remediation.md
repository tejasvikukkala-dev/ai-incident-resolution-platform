# Phase 6: restricted local Kubernetes remediation

The application defaults to `REMEDIATION_PROVIDER=simulated` and `REMEDIATION_ENABLED=false`. V6 also initializes a persistent emergency stop to **true**. This implementation does not authorize the first real operation. No Kubernetes remediation has been performed during implementation.

## Execution and authentication

`RemediationService` records a real plan only when explicitly configured with `REMEDIATION_PROVIDER=kubernetes`. Existing simulated plans stay simulated. `ControlledRemediationService` binds human approval to the plan, parameters, risk, incident/service/environment, RCA revision, target UID/generation/replicas, monitoring criteria, policy limits, and approval expiry. A real plan has exactly one action. High confidence never replaces approval; confidence below 0.50 is denied. LOCAL, DEV and STAGE require human approval; PROD and unknown environments are denied.

`RestrictedKubernetesClient` reads only `REMEDIATION_KUBECONFIG`, defaulting to `.local/kubernetes/incident-remediator.kubeconfig.json`. It does not use `KUBECONFIG`, `~/.kube/config`, in-cluster discovery, administrator certificates, auth plugins, or exec commands. The JSON kubeconfig must contain exactly one `docker-desktop` context, namespace `incident-demo`, user `incident-remediator`, a private token file, and a private CA file. Files must be owned by the process user, not symlinks, and readable/writable only by that user. The endpoint must equal the configured HTTPS literal-loopback endpoint. TLS validation is mandatory. Redirects, proxies and automatic transport retries are disabled.

Every client session performs a server-side SelfSubjectReview and negative access reviews before reading or writing a workload. The effective identity must be `system:serviceaccount:incident-demo:incident-remediator`, with only expected service-account/authenticated groups. Expired/missing/invalid credentials, unknown identities or unexpectedly privileged credentials fail closed. Client errors expose stable codes, not credential-bearing bodies.

The operator-only script `scripts/phase6-renew-local-credential.py` renews the already-approved local service-account token for one hour. It validates the current context and exact local endpoint before minting a token. This administrative setup operation is separate from the application; the application cannot mint tokens or change RBAC. Tokens are never committed or printed.

## Policy, approval and execution

1. Policy validates action, environment, service/namespace/deployment allowlists, risk, confidence, incident state, replica bounds, cooldown and attempts.
2. The approval UI displays real-versus-simulated mode, cluster/identity, target revision, current/proposed replicas, pod readiness, blast radius, expiry, confidence/evidence, monitoring criteria and rollback. A separate checkbox confirms the bound real action.
3. Approval requests include `confirmedBinding` for real plans. Approval and execution independently reject stale plans or changed workloads. Approval expires after five minutes.
4. Kafka dispatch only queues the persisted execution request. PostgreSQL has unique plan, approval and idempotency keys. Repeated events reference the existing request.
5. Redis leases use owner tokens, TTL and compare-and-renew/release Lua scripts. The lock spans the local cluster, namespace and entire workload (stronger than separate locks per environment or action). Changing an incident’s environment cannot bypass the fence. Redis failure blocks execution.
6. A PostgreSQL partial unique index fences the workload across the execution and verification lifecycle, including expired Redis leases. The committed `EXECUTING` intent precedes the single API write.
7. Pre-execution snapshots include deployment UID/generation/replicas, owned pods/readiness, identity/endpoint and monitoring evidence. Audit/timeline entries record intent, result, verification and rollback. Trace context is carried from dispatch into the worker.
8. Kubernetes readiness is necessary but not sufficient. Prometheus must observe both baseline and post-readiness windows. Only real `PASSED` verification resolves the incident.

There is no claim of exactly-once delivery across PostgreSQL and Kubernetes. An interrupted or uncertain write is **not replayed**. Its durable fence remains and the incident requires operator reconciliation. The platform deliberately has no automatic fence-clear endpoint.

## Allowlisted operations

- `SCALE_DEPLOYMENT`: `namespace=incident-demo`, `deployment=demo-service`, service `demo-service`; min 1, max 5 replicas, maximum delta 2. Captures current replicas; performs a resource-version guarded scale-subresource write; waits for observed generation and owned ready pods. The step target must equal the deployment parameter.
- `RESTART_POD`: target is the expected allowlisted deployment; parameters name namespace and pod. Verifies the pod → ReplicaSet → Deployment UID ownership chain. Deletes only the approved owned pod with a resource-version precondition; waits for a different owned ready replacement. Namespace RBAC additionally limits deletion to the operator-approved pod name.
- Other existing actions remain simulated-only. No shell, kubectl, SSH, scripts, arbitrary Kubernetes resources or database commands are exposed to the LLM or executor.

RBAC is namespace-scoped: read pods/ReplicaSets, read the named deployment, get/update/patch its scale subresource, and delete only the named approved pod. No ClusterRole/ClusterRoleBinding, cluster-admin, wildcard resource, wildcard API group or wildcard verb is granted. The named-pod permission must be refreshed by an operator after that pod is replaced; the application cannot change it.

## Monitoring and rollback

The Phase 5 Prometheus provider checks configured service/environment-scoped HTTP error ratio, latency, CPU and memory thresholds. Pod restarts and Kafka lag are optional unless configured as required. The default observation window is 30 seconds after a 30-second settling period following readiness. Both before and after evidence are persisted. Missing, stale, malformed, incomplete or out-of-threshold evidence is never success.

Failed or insufficient verification of a scale starts a committed `ROLLING_BACK` intent, restores the captured replica count only if the deployment UID/generation/current replicas still match the observed post-action state, waits for readiness, and verifies rollback using a new monitoring window. A successful rollback is `ROLLED_BACK`; the incident remains `FAILED` for investigation. Failed rollback or insufficient rollback evidence is `ROLLBACK_FAILED`, retaining the fence. Pod restart has no literal rollback; its verification failure is escalated, never labeled rolled back. The emergency stop blocks rollback writes too; stopping during execution requires manual recovery.

## API additions

- `GET /api/v1/approvals/{id}/execution-review` — bound real-action review; approver/admin only.
- `GET /api/v1/incidents/{id}/controlled-executions` — execution state, snapshots, policy, verification and rollback.
- `GET /api/v1/remediation-control` — configuration and persistent stop status.
- `POST /api/v1/remediation-control/emergency-stop` with `{"stopped":true}` — admin and CSRF protected. Releasing the stop additionally requires explicit Kubernetes/enabled configuration. The UI exposes stopping, not arming.
- Existing approve/reject endpoints remain; real approval additionally requires the reviewed `confirmedBinding` hash.

V6 adds `controlled_remediations` and `remediation_control`. V1–V5 remain unchanged. Legacy execution enums are preserved; richer control states live in the additive table.

Metrics: `platform_remediation_control_total{state=...}` covers requested, policy checked, approval, execution, denial, verification, success/failure and rollback transitions; `platform_remediation_verification_failures_total` counts unsuccessful monitoring decisions. Labels contain bounded states, not incident IDs, targets, prompts or credentials.

## Tests and local handoff

```bash
./mvnw test
DOCKER_HOST=unix://$HOME/.docker/run/docker.sock ./mvnw -Pintegration verify
cd frontend
npm test
npm run build
```

The normal tests and `ControlledRemediationIT` mock Kubernetes and monitoring. Integration tests use disposable PostgreSQL, Redis and Kafka. They cannot execute against the local or an external Kubernetes cluster.

Read-only inspection:

```bash
python3 scripts/phase6-renew-local-credential.py   # operator credential setup only, if expired
python3 scripts/phase6-verify-local.py            # 50 effective identity/RBAC checks
```

`ReadOnlyKubernetesPreflight` is a standalone Java entry point for the same restricted Java client. It reads the demo snapshot and never starts Spring workers or invokes execute/rollback.

A real demo still requires final approval, a current bound in-application approval, explicit Kubernetes mode/enabling, released emergency stop, fresh restricted credential, and actual Prometheus metrics for the Kubernetes demo workload. Docker-demo metrics must not be mistaken for Kubernetes-workload evidence. Existing Docker simulation does not make Kubernetes scaling cause recovery. Do not claim a successful real-remediation or rollback demo until those live operations and measurements have actually been performed.

### Repeatable mock demos

These exercise the complete persisted approval/execution/verification path without a Kubernetes cluster:

```bash
./mvnw -Pintegration '-Dit.test=ControlledRemediationIT#completeExecutionIsIdempotentAndVerified' verify
./mvnw -Pintegration '-Dit.test=ControlledRemediationIT#failedVerificationRollsBackAndDoesNotResolve' verify
./mvnw -Pintegration '-Dit.test=ControlledRemediationIT#insufficientEvidenceAndFailedRollbackRetainFence' verify
python3 scripts/phase6-java-preflight.py  # read-only real Java-client diagnostic after build
```

The live successful-remediation, rollback and pod-restart demonstrations remain unexecuted pending final approval and target-specific monitoring. They are not counted as successful integration tests.
