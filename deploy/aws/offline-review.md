# AWS staging review

Run from the repository root with Python 3 and Helm 3. CI and the manual publication job
run the same checks before image publication. No account, credentials or kubeconfig are needed.

```sh
python3 scripts/phase7/check-packaging.py
sh scripts/check-cloud-chart.sh
```

The chart test renders default and internal ALB configurations with synthetic values.
It checks rejection of missing certificates, weaker database TLS, HTTP identity endpoints,
inline password overrides and attempts to activate remediation. The ConfigMap only accepts
the non-secret keys defined in the chart schema. Extend that allowlist deliberately.

## Evidence required before staging

| Owner | Review artifact | Stop condition |
| --- | --- | --- |
| Release | Reviewed commit, matching scanned ECR digests, protected workflow approval | Missing scan or mutable image reference |
| Database | Restore rehearsal and Flyway validation through V10, lock budget for index build | Recovery untested or drift detected |
| Platform | Private connectivity to RDS, MSK and Redis, matching DLT partitions, internal ALB certificate | Public dependency or unverified trust chain |
| Identity | OIDC audience and role mapping, secret mounts, application role without workload mutation rights | Inline credentials or unexpected write access |
| Operations | Readiness probes, outbox age, DLT counts and rollback image digests | Unhealthy dependencies or growing backlog |

Use a synthetic alert and simulated execution for any separately authorized staging smoke test.
Stop rollout if readiness fails, approvals are bypassed or event lag keeps growing. Restore the
previous approved image digests and configuration while keeping the additive index. Reconcile
in-flight events by ID before considering replay. Follow the [database recovery plan](../../docs/operations/DATABASE-AND-DR.md)
for schema issues. Rendering cannot validate actual IAM, network routing, certificates or recovery.
