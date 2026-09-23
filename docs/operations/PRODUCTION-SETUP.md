# Production configuration and release procedure

This is readiness packaging, not permission to provision or deploy. No AWS resources were created.

Profiles: `local` activates `dev` defaults; both require externally supplied DB/dev passwords. `test` disables
real remediation and tracing; Testcontainers override endpoints. `prod` cannot be combined with these profiles,
requires OIDC and TLS-backed dependencies, disallows application migrations and real remediation, and uses
Hibernate schema validation. ProductionEnvironmentGuard validates before connections/workers start.

## Required settings and files

Mount `/run/secrets/app` with configtree files named DB_USERNAME, DB_PASSWORD, REDIS_USERNAME, REDIS_PASSWORD,
KAFKA_SASL_JAAS_CONFIG, optional PROMETHEUS_BEARER_TOKEN and `rds-ca.pem` (public trust material).
Set nonsecret DB_URL (verify-full), REDIS_HOST/PORT, KAFKA_BOOTSTRAP_SERVERS, OIDC_ISSUER_URI, OIDC_JWK_SET_URI,
OIDC_AUDIENCE and OLLAMA_BASE_URL. The chart provides placeholder endpoints that must be reviewed/replaced.
MSK JAAS is a secret file, not Helm `--set` or a shell argument. Do not print generated manifests containing secrets.

OIDC requires an enterprise public PKCE client with exact redirect `https://YOUR_HOST/auth/callback`, correct API
audience and `roles` claim controlled by the IdP. Roles: ADMIN/SRE/DEVELOPER/APPROVER/VIEWER; machine roles METRICS
and INGESTOR only where needed. Map the single trusted issuer's immutable subject to an active users.username
through reviewed onboarding. No automatic privileged account creation. Scope/subject formats and live IdP
interoperability require pre-production validation. SPA uses build-time public `VITE_OIDC_*`, never a client secret.

## Offline packaging commands

```sh
./mvnw -B -ntp -Pintegration verify
(cd frontend && npm ci --ignore-scripts && npm test && npm run build)
docker build -t incident-backend:review .
docker build -f frontend/Dockerfile -t incident-frontend:review \
  --build-arg VITE_OIDC_AUTHORITY=https://YOUR_ISSUER \
  --build-arg VITE_OIDC_CLIENT_ID=PUBLIC_CLIENT_ID .
helm lint deploy/helm/incident-platform
helm template incident deploy/helm/incident-platform > /tmp/incident-review.yaml
python3 scripts/phase7/check-packaging.py
```

The chart never creates database, broker, cloud resources, credentials or remediation privileges. Before a
future authorized release: scan dependencies/images, pin image and action digests, validate values/schema in a
disposable cluster, perform backup/migration rehearsal, configure IdP/users, precreate Kafka topics/ACLs, verify
monitoring queries, WAF/rate limits/network policies, perform restore testing, set environment reviewers and
budget alarms, then separately authorize deployment. No `helm upgrade` or AWS apply command is run here.

The application chart has no workload RoleBinding and automountServiceAccountToken=false. CSI/IRSA token
projection is separate from Kubernetes workload authorization. Validate CSI node/plugin token handling and
IAM trust in the actual target environment. ExistingSecret works without AWS IAM. HPA needs a metrics API;
PDB is not a substitute for multi-AZ scheduling/capacity planning.
