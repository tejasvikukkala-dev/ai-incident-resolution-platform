# Phase 6 local Kubernetes approval gate

This is the historical pre-creation plan. The user subsequently approved local cluster creation and restricted demo setup. See [current verified setup](phase6-local-setup/README.md) for the running resources, effective RBAC, and remaining application integration. No real remediation is authorized yet.

## Observed state

Read-only local configuration inspection:

- Bundled kubectl: `/Applications/Docker.app/Contents/Resources/bin/kubectl`.
- `kubectl config current-context`: `error: current-context is not set`.
- `kubectl config get-contexts`: no configured contexts.
- Docker Desktop reports Kubernetes **disabled**, provisioner **kind**, node count **1**, configured Kubernetes version **1.36.1**, and no error.
- No cluster endpoint or cluster identity has been validated.
- No Kubernetes API request, cluster creation, deployment, RBAC application, or remediation has been performed.

## Proposed setup, subject to approval

Enable Docker Desktop's built-in **single-node Kubernetes cluster on this Mac**, using its already configured **kind** provisioner, **one node**, and configured Kubernetes **1.36.1**. Docker Desktop downloads the required node/control-plane/system images. This is a local Docker Desktop installation, not an external cloud cluster. The exact image list/download size depends on the installed Docker Desktop version and must be reviewed before a substantial download.

Expected context: `docker-desktop`. This context does not exist yet. After setup, inspect the actual kubeconfig endpoint and local resolution, validate the cluster identity, and pin the explicitly approved endpoint/context. Do not use context-name matching alone as proof of locality. Do not load arbitrary kubeconfig authentication plugins into the application.

Before the first real remediation, present the actual current context, API endpoint, namespace, workload, RBAC, target revision/snapshot, and exact action for a separate approval. Permission to create the cluster is not permission to execute remediation.

Reference: [Docker Desktop Kubernetes setup](https://docs.docker.com/desktop/use-desktop/kubernetes/).

## Intended test scope

- Namespace: `incident-demo` (dedicated to this local demo).
- Deployment: `demo-service`.
- Service account: `incident-remediator`, with no token committed to source or supplied to AI.
- Initial scale test: capture current state, then scale **1 → 2** replicas after policy validation and explicit approval.
- Bounds: minimum 1, maximum 5, maximum delta 2.
- Rollback test: restore the captured previous replica count after failed monitoring verification; verify rollback separately.
- Restart test: select one pod whose owner chain proves it belongs to the approved deployment; bind its UID to the operation and wait for a ready replacement.
- Defaults stay `REMEDIATION_PROVIDER=simulated` and `REMEDIATION_ENABLED=false`.
- Production actions remain disabled.

## Proposed application RBAC

Use a namespaced Role and RoleBinding, never ClusterRoleBinding/cluster-admin:

| API group | Resource | Verbs | Scope |
|---|---|---|---|
| core | pods | get, list | `incident-demo` only |
| core | pods | delete | `incident-demo` only; application additionally validates deployment ownership and pod UID |
| apps | replicasets | get | `incident-demo` only, to verify pod owner chains |
| apps | deployments | get | resource name `demo-service` |
| apps | deployments/scale | get, update | resource name `demo-service` |

No wildcard verbs/resources, secret reads, exec/attach, workload creation, general deployment updates, or RBAC editing permissions. Standard RBAC cannot express a Deployment owner-chain condition for dynamically named pods; this is enforced by the provider in the dedicated demo namespace. Deployment scale writes use version preconditions, and pod deletion uses UID preconditions. These permissions are proposed, not installed.

Reference: [Kubernetes RBAC resource-name restrictions](https://kubernetes.io/docs/reference/access-authn-authz/rbac/).

## Implementation status at this gate

Phase 6 application implementation, additive V6 migration, unit/integration tests, frontend changes, and live demos are pending. Existing Phase 1–5 application files and applied migrations have not been modified. Only this review document has been created in the project. A pre-phase file-hash baseline is saved outside the project for the eventual change inventory.
