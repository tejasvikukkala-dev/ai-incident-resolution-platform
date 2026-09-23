# Bounded local capacity experiment

The existing denied plan is preserved; see existing-plan-denial.md. No application configuration, AI confidence, verification threshold, database row, demo-service Deployment, Pod, ConfigMap, or service-account RBAC is changed by this experiment.

The built-in degraded mode injects fixed errors independent of replica count and is deliberately unused. Only ordinary GET /work traffic is generated. The first localhost tunnel probe was throughput-limited and stopped. The first Service-routed Job reached elevated CPU in captured observations but no observed threshold breach; no alert was fabricated.

The second Service-routed trial uses an independent local Job named phase6-capacity-load-v2. It ramps 100 / 200 / 600 requests per second (offered maximum), at most 16 clients, for 290 seconds with Kubernetes activeDeadlineSeconds=300 and backoffLimit=0. It uses the already-installed Python image, no service-account token, non-root identity, read-only filesystem, dropped capabilities and a 500m CPU / 64Mi memory limit. demo-service retains its existing 250m CPU / 128Mi limit and single replica. The generator accesses only demo-service.incident-demo.svc.cluster.local:8090/work; new connections allow Kubernetes Service distribution if replicas are ever separately approved.

Prometheus measurements, not offered load, determine whether an incident is created. The normal alert endpoint is called only upon an existing error, latency or CPU threshold breach. RCA receives the honest load conditions, actual evidence, incident alerts/timeline, existing deployment context and historical RAG; no suggested action or confidence target is supplied. Kubernetes benefit is a hypothesis, not a demonstrated remediation outcome.

The namespace-scoped remediator identity remains reserved for application target inspection/remediation. Operator Kubernetes access is used only for creating/reading this separate bounded load Job and short-lived credential setup. No Kubernetes action is delegated to the AI or executed by the application.

REMEDIATION_ENABLED remains false and emergencyStop remains true. No approval/execute/kill-switch mutation endpoint is permitted by the orchestration helper. Load stops independently of the tool session, and TTL removes the generator afterward. No replica change or pod restart is authorized.
