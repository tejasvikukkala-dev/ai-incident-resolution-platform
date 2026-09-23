# Restricted Docker Desktop setup

This is setup only. No Phase 6 application executor, scaling, pod restart, fault injection, or rollback is enabled by these files.

## Resources

- `namespace.json`: dedicated `incident-demo` namespace with restricted Pod Security admission.
- `workload.json`: one-replica `demo-service`, ClusterIP Service, existing bounded synthetic Python workload in a ConfigMap, and `incident-remediator` service account.
- `rbac.template.json`: namespaced Role and RoleBinding. The setup script replaces `APPROVED_DEMO_POD_NAME` with the exact created pod name after verifying its ReplicaSet → Deployment owner chain.

The demo pod uses the namespace's default service account with token automount **disabled**. It does not receive the remediation credential. Its filesystem is read-only, it runs as UID/GID 65534, drops all Linux capabilities, and has 250m CPU / 128 MiB memory limits. The Service is ClusterIP only, with no public or NodePort exposure.

## Permission boundaries

- Pods and ReplicaSets: get/list/watch in `incident-demo`.
- Pod delete: **only the explicitly recorded demo pod name**. Pod collection deletion is not granted. When that pod is replaced, the Role must be explicitly reviewed/updated by an authorized operator before a subsequent restart. The remediation account cannot update its Role.
- Deployment reads: `demo-service` only. List/watch calls must include `metadata.name=demo-service` as a field selector.
- Deployment scale: get/update/patch of `demo-service` only.
- No general deployment mutation, pod creation/exec, secrets, namespace mutation, RBAC mutation, cross-namespace workload access, or wildcard resource operations.

RBAC controls API operations, not business-purpose approval. The future provider must additionally enforce approved plan/UID, workload owner chain, policy, preconditions, cooldown, idempotency, and kill switch before invoking an allowed operation. Possession of a permitted API operation is not approval to perform remediation.

Reference: [Kubernetes RBAC resource-name restrictions](https://kubernetes.io/docs/reference/access-authn-authz/rbac/). Default authenticated discovery grants may include URL patterns such as `/api/*`; these permit discovery GETs, not wildcard workload actions or cluster administration. No new ClusterRole or ClusterRoleBinding is created.

## Setup and verification scripts

`python3 scripts/phase6-setup-local.py` checks current context and the reviewed loopback endpoint, then creates the resources. It refuses to reapply if the namespace exists, so rerunning cannot silently reset replicas or replace a running workload.

`python3 scripts/phase6-verify-local.py` runs read-only workload queries and authorization reviews using the actual restricted token. It verifies positive and negative permissions and audits inherited RBAC bindings. Results are saved in `docs/phase6-local-setup/verification.json` without credentials.

Both scripts explicitly use `docker-desktop` and the reviewed endpoint `https://127.0.0.1:50540`. If the endpoint changes, stop and revalidate local cluster identity rather than automatically accepting it.

## Spring Boot authentication handoff

The **current Spring Boot application still contains only its dry-run executor**. A real Kubernetes remediation provider is not implemented or enabled yet. No application code or existing migration was changed for this setup.

Prepared restricted credential:

- `.local/kubernetes/incident-remediator.kubeconfig.json`: separate kubeconfig, context `docker-desktop`, namespace `incident-demo`, authinfo `incident-remediator`.
- `.local/kubernetes/incident-remediator.token`: short-lived TokenRequest JWT, requested lifetime one hour; not a permanent Kubernetes Secret.
- `.local/kubernetes/ca.crt`: the local cluster's public CA, for TLS verification.
- `.local/kubernetes/provider-environment.example`: credential path and conservative future provider settings (`simulated`, enabled `false`). This is a handoff example, not an implemented Spring property binding.

`.local/` is gitignored. Credential files have mode 0600, and the containing Kubernetes directory has mode 0700. The kubeconfig references the token file; it contains neither the administrator's client certificate nor its private key. The token is never printed in logs or supplied to AI.

The future Java provider must load **this explicit kubeconfig/CA/token file**, construct a client with TLS verification and the pinned local endpoint, and send the short-lived token as its Bearer credential. The API server authenticates it as `system:serviceaccount:incident-demo:incident-remediator`, as verified by `kubectl auth whoami` using that credential. It must never fall back to `~/.kube/config`, ambient administrative credentials, or exec plugins. Missing/expired credentials must fail closed. Do not simply enable a generic Kubernetes client's automatic kubeconfig discovery.

For an authorized operator to renew an expired local token (never the application itself):

```sh
umask 077
/Applications/Docker.app/Contents/Resources/bin/kubectl \
  --context=docker-desktop --namespace=incident-demo \
  create token incident-remediator --duration=1h \
  > .local/kubernetes/incident-remediator.token
```

Revalidate context and endpoint before renewal. The existing token file is owner-only. Do not print or commit its contents. Automatic renewal and client wiring remain part of the pending Phase 6 implementation.

Stop for final approval before the first real action. No setup authorization grants permission to scale or delete a pod.
