# Application Helm package

Offline: `helm lint deploy/helm/incident-platform` and `helm template incident deploy/helm/incident-platform`.
These commands do not contact a cluster. Defaults deliberately reference nonexistent image/endpoint placeholders.
Replace them with reviewed digests/endpoints, mount the existing secret or configured CSI class and configure
external prerequisites before any separately approved deployment.

Includes two Deployments/Services, ConfigMap, zero-permission ServiceAccount, probes, non-root/read-only security
contexts, resource limits, backend HPA and PDBs. Ingress is off by default; enabling requires ACM certificate ARN.
ALB uses one HTTPS origin for /api (backend) and / (frontend), with per-service health paths. Metrics are not
exposed through public ingress. Readiness includes DB/Redis/Kafka; liveness does not depend on those systems.

No Role/RoleBinding is needed for the normal app. Remediation RBAC is in a separate review-only directory; the
chart never mounts remediator credentials. No secrets are templated inline. HPA requires metrics-server or an
appropriate API provider; set replicas/resources/connection budget based on measurements. Production should add
cluster-specific topology-spread and egress NetworkPolicy/security-group rules after endpoint review.

The chart is rendered/linted here, not deployed or validated against EKS. Do not treat template defaults as a
complete infrastructure installation. ProductionEnvironmentGuard independently rejects real remediation.

Ingress idle timeout is 300 seconds to cover bounded synchronous AI document generation; analysis jobs remain
asynchronous. Review timeout and concurrency budgets together before exposing the service.
