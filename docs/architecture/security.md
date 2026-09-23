# Security architecture

- Local/dev: environment-supplied Basic credentials, loopback binding, session-bound CSRF token for writes.
- Prod: OIDC bearer API with signature/JWK, issuer, time and audience validation. Claims use a strict roles
  allowlist. Immutable `sub` must match an active provisioned database user; actor IDs are not derived from email.
- React optional OIDC mode uses authorization code + PKCE; public client ID only, no client secret. Transient
  login state uses sessionStorage; tokens are memory-only. Reauthentication is required after refresh/expiry;
  silent refresh and IdP-wide logout are not implemented. Local logout clears local credentials.
- ADMIN controls real dispatch and emergency stop; APPROVER can approve/reject; SRE writes operational data;
  DEVELOPER/VIEWER have read access. METRICS and INGESTOR are narrowly scoped machine roles, not general UI access.
- Basic is disabled in OIDC mode. CSRF is exempt only for explicit bearer authorization and the authenticated
  monitoring integration; local Basic mutation protection remains. CORS is same-origin by default; ALB routes
  SPA/API under one origin. Do not set wildcard credentialed CORS.
- Actuator exposes health publicly without production detail; metrics require authorization; docs disabled in prod.
  Structured error bodies do not expose stack traces. Review logs/raw grounding results under restricted retention.
- TLS at ALB, verified RDS TLS, Redis TLS, MSK SASL_SSL; encryption at rest through KMS.
- ALB/WAF and reverse-proxy body/rate controls must be configured before public exposure. No application-wide
  rate limiter is claimed. Use a per-client integration budget, especially AI and ingestion routes.
- Secrets come from ignored environment files locally or CSI/Secrets Manager configtree in production. Normal
  application SA has no workload RBAC and no auto-mounted token. Never distribute the local remediator kubeconfig.

Prompt injection is treated as untrusted evidence: prompts separate instruction/data/history; validation checks
allowlisted action types, evidence IDs, targets, confidence, structured parameters, and grounding. This reduces
risk but is not a mathematical guarantee against malicious model output. Human authorization is still mandatory.

No paid infrastructure or external cluster is accessed in this phase. Existing local credentials are not
packaged. This workspace was not a Git repository: ignore/scanning preparation cannot prove nonexistent Git
history is clean. Run full-history secret scanning after import, and rotate anything ever exposed.
