# AWS target architecture (not deployed)

```mermaid
flowchart TD
  User[Internet / corporate users] --> Edge[ACM TLS / ALB / reviewed WAF]
  IdP[Enterprise OIDC provider] --> User
  subgraph VPC[Multi-AZ VPC]
    Edge --> FE[React Nginx pods]
    Edge --> API[Spring Boot pods on private EKS]
    API --> RDS[RDS PostgreSQL + pgvector / Multi-AZ]
    API --> Redis[ElastiCache TLS / failover]
    API --> MSK[MSK private brokers / SASL_SSL]
    API --> Model[Private Ollama or future hosted adapter]
    API --> OTel[OTel collector]
    OTel --> CW[CloudWatch / compatible Prometheus]
    CW --> G[Grafana]
    SM[Secrets Manager + KMS] --> CSI[CSI / workload identity]
    CSI --> API
    ECR[ECR immutable images] --> API
    ECR --> FE
    S3[S3 encrypted exports / future feature]
  end
  CI[GitHub Actions OIDC + release approval] --> ECR
```

Use isolated public ALB subnets and private application/data subnets across multiple AZs, no public databases,
security-group references, restricted egress/VPC endpoints, encryption, backup and budget controls. Infrastructure
provisioning is intentionally absent. S3 is a future artifact/archive capability, not current application storage.

`deploy/helm/incident-platform` packages only application workloads. External prerequisites: EKS capacity,
ALB controller, TLS certificate/DNS, CSI + AWS provider, IAM association, existing secrets, database migrations,
Kafka topics/ACLs, Redis credentials and monitoring. Image/endpoint placeholders intentionally prevent accidental
deployment. No production remediation role is granted. See [AWS artifacts](../../deploy/aws/README.md).
