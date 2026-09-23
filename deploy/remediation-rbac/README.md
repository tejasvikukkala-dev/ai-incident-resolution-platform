# Remediation identity boundary

The application Helm chart creates no RoleBinding and does not mount a Kubernetes token.
The existing restricted local RBAC in `kubernetes/` is the tested Phase 6 implementation.
The template below is a security-review artifact only. It is not bundled into the application release.
Do not apply it to EKS in Phase 7: the Java client intentionally rejects non-local endpoints.
Production enablement requires a separate reviewed provider/credential lifecycle, isolated execution worker,
exact namespace/deployment allowlists, short-lived projected identity, explicit per-operation approval and monitoring.
Pod deletion cannot be constrained by Kubernetes RBAC label selectors: enumerate exact pod resourceNames
through a trusted reconciler and preserve owner UID checks in the provider. No broad pod deletion is granted.
