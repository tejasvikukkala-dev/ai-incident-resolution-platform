# AWS readiness artifacts — never provisioned

All account IDs, regions, ARNs, repositories and endpoints are placeholders. There is no Terraform apply,
AWS provisioning command or EKS deployment in CI. A future deployment needs explicit budget and infrastructure approval.

ALB (ACM HTTPS, WAF limits, corporate access where appropriate) → private EKS application pods.
RDS PostgreSQL + pgvector, ElastiCache TLS and provisioned MSK SASL/SCRAM are private, Multi-AZ supporting services.
Use KMS encryption, VPC endpoints, approved egress and separate infrastructure/application/migration identities.

IAM templates contain exact actions. Replace placeholders with resource-specific ARNs before review.
`ecr:GetAuthorizationToken` requires Resource `*` because AWS does not support repository scoping for that action;
image push permissions are scoped to exactly two repositories. This does not grant wildcard Kubernetes RBAC.
The log-stream/S3 prefix wildcards are bounded resource prefixes, not unrestricted actions.
The application has no S3 feature yet: do not attach the future S3 policy until that feature is approved.
The monitoring policy belongs to the collector, not the application. Provision log groups with the infrastructure role.
CI uses GitHub OIDC, exact repository + `release` environment subject, never long-lived keys.
Image publishing and cluster deployment must use different roles. No deployment role is attached in Phase 7.

Secrets: mount ASCP/CSI output at `/run/secrets/app`; Spring configtree reads the named files. Do not use a
ConfigMap for credentials. ExistingSecret is an alternative for non-AWS environments. Kubernetes etcd encryption
and strict RBAC are required if synchronizing Secret objects. Rotation requires controlled pod rollout because
pooled DB/Redis/MSK clients do not all hot-reload. CSI, AWS Load Balancer Controller and metrics-server are
infrastructure prerequisites, not installed by this chart. IRSA trust is exact SA/namespace; Pod Identity is an
alternative. Confirm driver support and token projection in the target cluster before enabling CSI.

OIDC: configure public SPA authorization-code + PKCE client; exact HTTPS redirect `/auth/callback`, API audience,
short-lived access tokens and trusted `roles` claim. Register immutable issuer subjects as active existing users
(username = subject) using a reviewed onboarding process. Account provisioning and IdP configuration remain
operator tasks; unprovisioned identities fail closed. No user is granted rights by email or browser claims.

Sources: [AWS ASCP](https://docs.aws.amazon.com/secretsmanager/latest/userguide/ascp-examples.html),
[MSK SCRAM](https://docs.aws.amazon.com/msk/latest/developerguide/msk-password-tutorial-connect.html),
[GitHub AWS OIDC](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws).
