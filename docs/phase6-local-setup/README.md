# Restricted local Kubernetes setup — verified

Verified at 2026-09-16T16:09:50.510757+00:00.

- Current context: `docker-desktop`.
- API endpoint: `https://127.0.0.1:50540` (loopback; Docker Desktop kind).
- Namespace: `incident-demo`.
- Deployment: `demo-service`; desired/ready/available = 1/1/1.
- Pod: `demo-service-58d4d9b6db-tksjr`, Running.
- Actual restricted identity: `system:serviceaccount:incident-demo:incident-remediator`.
- RoleBinding: `incident-demo/incident-remediator` → Role `incident-remediator` → ServiceAccount `incident-demo/incident-remediator`.
- Short-lived token expires: 2026-09-16T16:34:10+00:00. No token is present in this report.
- **No scale, restart, pod deletion, or other remediation performed.**

The administrative kubeconfig remains unchanged and was used only for the explicitly authorized resource/RBAC setup and RBAC inspection. All reported authorization checks and workload reads used the dedicated service-account token, not administrator impersonation.

## Role permissions

| API group | Resource | Names | Verbs |
|---|---|---|---|
| core | pods | namespace-scoped | get, list, watch |
| core | pods | demo-service-58d4d9b6db-tksjr | delete |
| apps | replicasets | namespace-scoped | get, list, watch |
| apps | deployments | demo-service | get, list, watch |
| apps | deployments/scale | demo-service | get, update, patch |

There are no wildcard API groups, resources, or verbs in this Role or the identity's inherited resource permissions, and no cluster-admin binding for this identity. No ClusterRole/ClusterRoleBinding was created. Standard authenticated API discovery includes URL patterns such as `/api/*`; these do not authorize workload changes. Other namespace RoleBindings were audited: only the intended RoleBinding applies.

Pod deletion is narrower than namespace scope: it is granted only for the recorded pod name. Any replacement pod requires an explicit operator RBAC update before another restart. The application must still validate pod UID/ownership, policy, and approval; RBAC cannot determine the business purpose of a delete request.

## Effective authorization checks

These results came from `kubectl --kubeconfig=.local/kubernetes/incident-remediator.kubeconfig.json --context=docker-desktop auth can-i ...`. All results matched their expected allow/deny values. Resource-name-scoped deployment listing was also exercised with a field selector.

| Verb | Resource | Subresource | Namespace | Result |
|---|---|---|---|---|
| `get` | `pods` | — | incident-demo | YES |
| `get` | `replicasets.apps` | — | incident-demo | YES |
| `get` | `deployments.apps/demo-service` | — | incident-demo | YES |
| `list` | `pods` | — | incident-demo | YES |
| `list` | `replicasets.apps` | — | incident-demo | YES |
| `list` | `deployments.apps/demo-service` | — | incident-demo | YES |
| `watch` | `pods` | — | incident-demo | YES |
| `watch` | `replicasets.apps` | — | incident-demo | YES |
| `watch` | `deployments.apps/demo-service` | — | incident-demo | YES |
| `delete` | `pods/demo-service-58d4d9b6db-tksjr` | — | incident-demo | YES |
| `get` | `deployments.apps/demo-service` | scale | incident-demo | YES |
| `update` | `deployments.apps/demo-service` | scale | incident-demo | YES |
| `patch` | `deployments.apps/demo-service` | scale | incident-demo | YES |
| `get` | `secrets` | — | incident-demo | NO |
| `list` | `secrets` | — | incident-demo | NO |
| `watch` | `secrets` | — | incident-demo | NO |
| `create` | `namespaces` | — | incident-demo | NO |
| `delete` | `namespaces` | — | incident-demo | NO |
| `create` | `roles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `update` | `roles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `patch` | `roles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `delete` | `roles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `create` | `rolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `update` | `rolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `patch` | `rolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `delete` | `rolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `create` | `clusterroles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `update` | `clusterroles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `patch` | `clusterroles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `delete` | `clusterroles.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `create` | `clusterrolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `update` | `clusterrolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `patch` | `clusterrolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `delete` | `clusterrolebindings.rbac.authorization.k8s.io` | — | incident-demo | NO |
| `list` | `pods` | — | default | NO |
| `get` | `deployments.apps/demo-service` | — | default | NO |
| `patch` | `deployments.apps/demo-service` | scale | default | NO |
| `list` | `pods` | — | kube-system | NO |
| `get` | `deployments.apps/demo-service` | — | kube-system | NO |
| `patch` | `deployments.apps/demo-service` | scale | kube-system | NO |
| `delete` | `pods/unrelated-pod` | — | incident-demo | NO |
| `create` | `pods` | — | incident-demo | NO |
| `create` | `pods` | exec | incident-demo | NO |
| `delete` | `deployments.apps/demo-service` | — | incident-demo | NO |
| `patch` | `deployments.apps/demo-service` | — | incident-demo | NO |
| `patch` | `deployments.apps/other-workload` | scale | incident-demo | NO |
| `*` | `*` | — | incident-demo | NO |
| `*` | `pods` | — | incident-demo | NO |
| `get` | `*` | — | incident-demo | NO |
| `create` | `serviceaccounts/incident-remediator` | token | incident-demo | NO |

## Spring Boot credential handoff and stop point

See [authentication instructions](../../kubernetes/phase6/README.md#spring-boot-authentication-handoff). The separate kubeconfig references an owner-only, one-hour service-account token file and the verified local CA/endpoint. It contains no administrator certificate or private key. Credentials are gitignored and were not sent to AI.

**The real Spring Boot Kubernetes provider is still pending Phase 6 implementation.** The existing backend remains dry-run; preparing credentials does not enable execution. The future provider must explicitly load this restricted credential, verify the local endpoint, disable ambient/admin kubeconfig fallback, and fail closed on missing/expired credentials. Provider integration and its policy/approval safety gates must be tested before final real-remediation approval.

## Files created or changed in this setup

- `kubernetes/phase6/namespace.json`
- `kubernetes/phase6/workload.json`
- `kubernetes/phase6/rbac.template.json`
- `kubernetes/phase6/README.md`
- `scripts/phase6-setup-local.py`
- `scripts/phase6-verify-local.py`
- `docs/phase6-local-setup/verification.json`
- `docs/phase6-local-setup/README.md`
- `docs/phase6-local-cluster-plan.md` (historical plan annotated with current results)
- Private generated files under `.local/kubernetes/`: `rbac.applied.json`, `incident-remediator.token`, `incident-remediator.kubeconfig.json`, `ca.crt`, `provider-environment.example`.

No application source, existing migrations, Docker services, or external clusters were changed. The setup/verification scripts passed Python syntax validation; this setup did not require rebuilding the application.
