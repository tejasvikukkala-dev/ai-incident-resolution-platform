# Phase 7 final quality review

## Verification

- Backend clean verify: 176 unit/web tests (175 passed, 1 optional live-AI skipped), 44 integration tests passed.
  Total: 219 passed, 1 skipped. Local test JVM was Java 18.0.1; compilation targets Java 17. Docker build/runtime
  uses Java 17 and CI config selects Java 17; the workflow itself has not run on GitHub in this workspace.
- Frontend: 19 passed; TypeScript/Vite production build passed; existing >500 kB main-chunk warning remains.
- Both production images built locally. Non-root users 65532:65532 and 101:101 verified. Frontend nginx config
  passes on a read-only filesystem. Backend production startup without secrets fails closed with networking disabled.
- Helm lint passed; default and CSI/HTTPS-ingress variants rendered offline. No cluster deployment performed.
- Performance: isolated Testcontainers serial HTTP smoke; exact latest measurements in performance-baseline.json.

## Security findings and fixes

Initial backend image: **13 critical / 72 high**. Initial frontend image: **3 critical / 59 high**.
Updated Boot 3.2.0 → 3.5.16, springdoc 2.5.0 → 2.8.17, Fabric8 6.13.5 → 6.14.0 and required PostgreSQL Flyway module.
Targeted overrides newer than the Boot BOM: Netty 4.1.137.Final, Tomcat 10.1.60, PostgreSQL JDBC 42.7.13 and
OkHttp BOM 4.12.0. Replaced backend runtime with Temurin 17 JRE Noble; frontend uses Nginx 1.30 Alpine with
package updates during build. No vulnerability suppressions or weakened scan thresholds were added.

Final Trivy image scans: **backend 0 high / 0 critical; frontend 0 high / 0 critical**. npm audit: **0 findings at
all severities**. Full JSON reports and image IDs are retained. Image scans were filtered to high/critical;
this is not a claim of zero medium/low findings or penetration-test certification. Advisory data changes over time.
Scanner runtime was Trivy 0.61.0 with current downloaded DB; CI uses a verified pinned v0.36.0 scanner action.
OWASP dependency-check is configured as an optional additional Maven profile; it was not separately run locally.

## Source/configuration review

- Production environment guard rejects mixed profiles, missing required settings, insecure dependency configuration,
  automatic migrations, enabled real remediation or the local-only Kubernetes provider in prod.
- OIDC audience/roles/account authorization tests pass; Basic remains local and its hard-coded default password
  was removed. CSRF remains for local Basic writes; only explicit bearer credentials bypass it in OIDC mode.
- Normal app Helm SA has no workload Role/RoleBinding or mounted Kubernetes token. Separate remediation RBAC
  is review-only. No wildcard Kubernetes grants, cluster-admin, shell executor or administrator fallback added.
- V1–V9 bytes match the captured checksums. No new schema migration or domain redesign.
- Ignore/build-context rules exclude private environments, .local, kubeconfigs, credentials and generated artifacts.
  Offline credential-pattern scan passes; not equivalent to exhaustive full-history secret detection.
- No Git repository/history existed, so no commit was created and no historical-secret guarantee is claimed.
- No TODO/FIXME/XXX markers found in main Java/frontend source. Existing skeleton interfaces and historical
  evidence were preserved intentionally. Import cleanup/dead-code elimination was not substituted for functional review.
- Dependency review retained both Fabric8 client modules because the restricted OkHttp transport factory uses them.
  Optional hosted AI providers are configuration-design artifacts, not falsely advertised implemented adapters.
- Documentation links and IAM JSON pass offline checks. Action refs are verified immutable commits.
- Local Compose/test infrastructure images are not the production Helm dependencies and were not all security-scanned;
  production RDS/MSK/Redis patch management remains an operator responsibility.

## Remaining release work

Validate real IdP/onboarding, AWS CSI/IAM and network/WAF/rate policies in an explicitly approved staging system;
configure GitHub required reviewers/branch restrictions; pin release image digests and publish provenance; rehearse
backup restore and failure recovery; measure sustained concurrency. Hosted AI adapters, native AMP request signing,
production executor identity and production remediation remain future work. OIDC silent renewal/IdP-wide logout
are not implemented. No live-AI, live rollback, cloud deployment or real remediation was attempted in Phase 7.

## Preserved operational result

The prior controlled local operator test remains documented as demo-service **1 → 2** with PASSED monitoring and
disabled execution afterward. Its AI-independent source and the original NO_ACTION / 0.30 / DENY RCA are preserved.
