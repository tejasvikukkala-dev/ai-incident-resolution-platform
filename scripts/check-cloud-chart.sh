#!/bin/sh
# Only render synthetic values. This script never contacts a cluster or an AWS API.
set -eu
chart=deploy/helm/incident-platform
helm lint "$chart" --strict
helm template incident "$chart" >/dev/null
rendered=$(helm template incident "$chart" --set ingress.enabled=true \
  --set-string ingress.certificateArn=arn:aws:acm:us-east-1:000000000000:certificate/offline)
require_line() {
  printf '%s\n' "$rendered" | grep -Eq "$1" || { echo "Missing chart invariant: $1" >&2; exit 1; }
}
require_line '^kind: Ingress$'
require_line 'alb.ingress.kubernetes.io/scheme: internal$'
require_line '^  REMEDIATION_ENABLED: "false"$'
require_line '^  REMEDIATION_PROVIDER: simulated$'
require_line '^  SPRING_PROFILES_ACTIVE: prod$'
if printf '%s\n' "$rendered" | grep -Eq '^kind: (Secret|ClusterRole|Role|ClusterRoleBinding|RoleBinding)$|automountServiceAccountToken: true'; then
  echo "Unexpected inline secret or workload privileges" >&2
  exit 1
fi
reject_override() {
  if helm template incident "$chart" "$@" >/dev/null 2>&1; then
    echo "Unsafe chart override accepted" >&2
    exit 1
  fi
}
reject_override --set ingress.enabled=true
reject_override --set-string config.REMEDIATION_ENABLED=true
reject_override --set-string config.SPRING_APPLICATION_JSON=unexpected
reject_override --set-string config.DB_PASSWORD=unexpected
reject_override --set-string 'config.DB_URL=jdbc:postgresql://db/app?sslmode=disable'
reject_override --set-string config.OIDC_ISSUER_URI=http://identity.invalid
echo "Offline Helm checks passed"
