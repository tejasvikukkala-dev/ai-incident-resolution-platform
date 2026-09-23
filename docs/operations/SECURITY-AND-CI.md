# Security checks and release gates

`ci.yml` compiles/tests backend, runs isolated-container integration tests, installs/tests/builds frontend,
runs npm audit, validates migration/packaging invariants, renders Helm, builds images and runs Trivy filesystem /
secret / dependency / container checks. High/critical findings block. The manual deployment gate only publishes
a review bundle. It does not deploy. `release.yml` is manually triggered, disabled unless ENABLE_IMAGE_PUBLISH=true,
uses a protected `release` environment, reruns tests/scans and can push approved images to pre-existing ECR using
short-lived GitHub OIDC. No AWS resources or access keys are created.

Repository owners must configure required reviewers, prevent self-approval, protected main branch and allowed
release branches for `release` and `production-review`. YAML cannot configure those GitHub environment protections.
Do not enable publishing until configured; actions are pinned to verified commit SHAs (see docs/phase7/action-pins.json); review Dependabot updates before release. Container image tags are templates: release by scanned immutable digest with SBOM and
provenance. No automatic production rollout occurs on push or approval of an application remediation plan.

Local checks:
```sh
python3 scripts/phase7/check-packaging.py
(cd frontend && npm audit --audit-level=high)
./mvnw -B -ntp -Psecurity-scan verify
```
The optional OWASP dependency-check profile fails CVSS≥7; NVD_API_KEY is an optional secret supplied through its
named environment variable (never embedded in pom). Initial NVD synchronization can be slow/rate-limited. Trivy
also scans transitive JAR contents in the final image. A scanner configuration is not evidence of a clean scan;
consult Phase 7 results and rerun against current advisories before release.

Credential-pattern checking is a narrow offline guard, not a complete secret scanner. Use a full-history tool
such as Gitleaks/Trivy and human review before publication. `.local`, `.env*`, kubeconfigs, private keys, build
outputs, npm/Maven caches are excluded from Git/image contexts. Screenshots/JSON evidence can still contain
operational identifiers: review/redact them for a public portfolio without changing authoritative originals.

Known release gates: current dependency baseline must pass fresh vulnerability review; real OIDC provider and
AWS/CSI integration are untested; paid infrastructure and production remediation remain unauthorized. Do not
claim penetration testing, compliance certification, business MTTR reduction or production traffic results.
