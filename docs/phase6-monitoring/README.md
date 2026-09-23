# Phase 6 monitoring prerequisite — completed without remediation

A local, read-only collector now exposes the existing Kubernetes demo pods to the Docker Compose Prometheus instance. No metrics-server, cAdvisor, additional image, package download or workload rollout was needed. The collector uses Python's standard library and listens only on `127.0.0.1:18091`.

The collector authenticates as **system:serviceaccount:incident-demo:incident-monitor**, a separate namespace-scoped read-only identity. The Spring Boot remediation identity remains **system:serviceaccount:incident-demo:incident-remediator**, with its existing permissions unchanged. There is no administrator credential in the collector or application. The monitoring Role permits get/list pods, get pod proxy, get ReplicaSets, and get only deployment demo-service. It grants no write, exec, secret, node, cross-namespace, wildcard or cluster-admin permission. GET-only pod proxy is namespace-scoped because Kubernetes RBAC cannot select future pod names by deployment label; the collector additionally verifies the Pod → ReplicaSet → Deployment UID chain and rejects unrelated pods. No ClusterRole/ClusterRoleBinding was created.

## What is measured

- Request/error counters and latency histogram: actual `/metrics` output of each owned pod, accessed through authenticated Kubernetes pod proxy. Counters retain pod UID labels so multiple pods are not mixed behind a load-balanced service endpoint.
- CPU: actual Python process user+system CPU seconds; Prometheus calculates its rate divided by the **actual pod CPU limit**, currently 250m (0.25 core).
- Memory: actual process resident memory from `/proc/self/statm`, divided by the **actual pod memory limit**, currently 128 MiB. This is process RSS, not total cgroup working set or node memory. It matches the existing process-memory verification model; no unavailable container or node metric is claimed.
- Workload health: actual desired/available replicas, pod readiness, observed deployment generation and container restart count from Kubernetes API responses.
- P95 latency is a histogram estimate. The lowest existing bucket is 50 ms, so a 47.5 ms estimate does not imply that individual requests were timed to that precision.

Missing, malformed, nonfinite or incomplete pod metrics cause collection failure, not zero substitution or cached success. Recording rules suppress required evidence if the scrape fails or owned/ready/available replicas do not equal the desired count. CPU normalization is stricter than treating one CPU core as the limit for a 250m pod. The four verification thresholds and required flags are unchanged.

## Actual Prometheus target

- Job: `kubernetes-demo-service`
- Labels: `service=demo-service`, `environment=local`, `cluster=docker-desktop`
- Scrape URL: `http://host.docker.internal:18091/metrics` (localhost collector, not the Docker synthetic workload)
- Target status: **UP**, no scrape error
- Scrape/evaluation interval: 5 seconds

## Captured baseline

Captured at **2026-09-16T22:10:55.431623+00:00**. The baseline covers 30 seconds before any remediation. Full instant samples, labels, timestamps and range samples are in [baseline.json](baseline.json).

| PromQL query | Returned instant value | Maximum in baseline window | Unchanged threshold |
|---|---:|---:|---:|
| `incident:http_error_ratio{service="demo-service",environment="local"}` | 0 | 0 | 0.01 |
| `incident:http_latency_p95_seconds{service="demo-service",environment="local"}` | 0.0475 | 0.0475 | 0.5 |
| `incident:cpu_utilization_ratio{service="demo-service",environment="local"}` | 0.03814906667 | 0.04613946667 | 0.85 |
| `incident:memory_utilization_ratio{service="demo-service",environment="local"}` | 0.1745300293 | 0.1745300293 | 0.9 |

Additional actual query results:

- `up{job="kubernetes-demo-service"}` → **1**
- `sum(rate(http_server_requests_seconds_count{job="kubernetes-demo-service"}[20s]))` → **3.8666666666666667**
- `process_cpu_seconds_total{service="demo-service",environment="local"}` → **136.034638**
- `process_cpu_limit_cores{service="demo-service",environment="local"}` → **0.25**
- `process_resident_memory_bytes{service="demo-service",environment="local"}` → **23412736**
- `process_memory_limit_bytes{service="demo-service",environment="local"}` → **134217728**
- `incident_demo_workload_desired_replicas{service="demo-service",environment="local"}` → **1**
- `incident_demo_workload_available_replicas{service="demo-service",environment="local"}` → **1**
- `incident_demo_ready_pods{service="demo-service",environment="local"}` → **1**
- `incident_demo_container_restarts_total{service="demo-service",environment="local"}` → **0**

The existing Java `PrometheusOperationalEvidenceProvider` was exercised directly against live Prometheus without starting Spring workers or calling an execution method. All four checks returned HEALTHY with seven samples each over a complete 30-second window. See [java-evidence.json](java-evidence.json). An initial live probe did not pass its strict completeness/health assertion; subsequent fresh captures passed, without changing thresholds, timeouts or required checks. This behavior remains fail-closed.

## First-action handoff — still blocked

| Item | State |
|---|---|
| Current context | `docker-desktop` |
| Actual API endpoint | `https://127.0.0.1:50540` |
| Effective remediation identity | `system:serviceaccount:incident-demo:incident-remediator` (Java read-only preflight verified) |
| Target | `incident-demo/demo-service` |
| Deployment UID | `34d8085f-1cde-4a8f-aede-49433f669ff4` |
| Generation | 1 |
| Current replicas | **1 desired / 1 available / 1 ready** |
| Proposed replicas | **2**, not requested or executed |
| Policy/execution gate | **DENY** in the current disabled runtime |
| Human approval | No real remediation plan or approval request submitted; no approval granted |
| Provider | `simulated` |
| Configuration kill switch | `REMEDIATION_ENABLED=false` |
| Persistent emergency stop | **true** |
| Monitoring prerequisite | Current real evidence now available for all four required checks |
| Verification criteria | 30-second baseline; 30-second settling period after readiness, then a 30-second post-action window; error ratio ≤0.01, p95 latency ≤0.5s, CPU-limit utilization ≤0.85, RSS/memory-limit ratio ≤0.90. Missing evidence cannot pass. |
| Rollback | For an approved scale, capture replicas before writing; restore **1** only if UID/generation/current replicas still match the post-action snapshot; wait for readiness and verify rollback using Prometheus. Failed/inconclusive verification does not resolve the incident. |

Deployment and Service specifications and UIDs were compared before/after setup and remain unchanged. The original pod UID is unchanged. No SCALE_DEPLOYMENT, RESTART_POD, rollback, workload restart, synthetic degradation or recovery action was performed. The application remains healthy. See [handoff.json](handoff.json) and [remediation-identity.json](remediation-identity.json).

## Reproduce and maintain monitoring

From the project root:

```bash
# First-time monitoring setup; only the separate monitoring SA/Role/RoleBinding.
python3 scripts/phase6-setup-monitoring.py

# Run collector in a dedicated terminal if it is not already running.
python3 observability/kubernetes-demo/collector.py

docker compose exec -T prometheus promtool check config /etc/prometheus/prometheus.yml
docker compose kill --signal SIGHUP prometheus

python3 scripts/phase6-verify-monitoring.py
python3 scripts/phase6-java-evidence.py

# Renew the short-lived monitoring token when needed; no workload/RBAC changes.
python3 scripts/phase6-setup-monitoring.py --renew-only
```

The collector rereads its private token on every API request, so token renewal does not restart the workload or collector. An expired credential makes the target fail and evidence disappear; it does not silently grant access or fabricate successful samples. This development collector is a host process and must be restarted after a host reboot. Private credentials and its PID/log are under `.local/kubernetes-monitor/` and are not included in source artifacts.

The current monitoring credential expires at **2026-09-16T23:10:54+00:00**. Renew it before a later approved live test if necessary. Remediation credentials have their own separate expiry and renewal procedure.

## Tests

- Collector unit tests: **8 passed** (actual limits, missing samples/limits, nonfinite values, ownership, readiness and label validation).
- `promtool check config`: **passed**, all six recording/alert rules valid.
- `promtool test rules`: **4 scenarios / 16 assertions passed** (healthy normalization, missing target, incomplete replicas and unready workload).
- Live Prometheus target and 30-second ranges: **passed**.
- Live unchanged Java evidence provider: **4 required checks HEALTHY, 7 samples each**.
- Monitoring RBAC: **14 effective permission checks passed**.
- No application Java, frontend source, migration or verification-policy threshold was changed in this monitoring step. Existing full backend/frontend regression results remain recorded in the Phase 6 report.

```bash
python3 -m unittest discover -s observability/kubernetes-demo -p 'test_*.py' -v
docker compose exec -T -w /etc/prometheus prometheus promtool test rules phase6-rules-test.yml
```

## Files

Created:

- `observability/kubernetes-demo/collector.py`
- `observability/kubernetes-demo/test_collector.py`
- `observability/prometheus/phase6-rules-test.yml`
- `kubernetes/phase6/monitoring-rbac.json`
- `scripts/phase6-setup-monitoring.py`
- `scripts/phase6-verify-monitoring.py`
- `scripts/phase6-java-evidence.py`
- This README and `setup.json`, `baseline.json`, `raw-metrics.txt`, `java-evidence.json`, `remediation-identity.json`, `handoff.json` in `docs/phase6-monitoring/`.

Modified:

- `observability/prometheus/prometheus.yml` — local collector scrape job.
- `observability/prometheus/rules.yml` — limit-normalized pod metrics and complete-workload readiness gating; existing Docker demo alert remains unchanged.
- `PHASE6-CHANGES.md` — link the resolved monitoring prerequisite.

The local read-only API proxy approach follows [Kubernetes API access](https://kubernetes.io/docs/tasks/administer-cluster/access-cluster-api/) and [Prometheus scrape/recording configuration](https://prometheus.io/docs/prometheus/latest/configuration/configuration/). No external Kubernetes cluster was contacted.
