#!/usr/bin/env bash
# Local HTTP smoke flow only; remediation remains a server-side simulation.
set -euo pipefail
BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
API_USER="${DEV_USERNAME:-devadmin}"
API_PASSWORD="${DEV_PASSWORD:?Set DEV_PASSWORD}"
SMOKE_DIR="$(mktemp -d "${TMPDIR:-/tmp}/incident-phase2.XXXXXX")"
NONCE="$(python3 -c 'import uuid; print(uuid.uuid4())')"
SERVICE="smoke-$NONCE"
DETECTED="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
json_value() {
  python3 -c 'import json,sys; v=json.load(sys.stdin); print(v[sys.argv[1]])' "$1"
}
curl --max-time 20 --fail-with-body -sS -u "$API_USER:$API_PASSWORD" -c "$SMOKE_DIR/cookies" "$BASE_URL/api/v1/csrf" > "$SMOKE_DIR/csrf.json"
CSRF="$(json_value token < "$SMOKE_DIR/csrf.json")"
request() {
  local method="$1" path="$2"
  shift 2
  # Basic authentication can rotate CSRF state. Refresh immediately before each mutation.
  if [ "$method" != GET ]; then
    curl --max-time 20 --fail-with-body -sS -u "$API_USER:$API_PASSWORD" -b "$SMOKE_DIR/cookies" -c "$SMOKE_DIR/cookies" "$BASE_URL/api/v1/csrf" > "$SMOKE_DIR/csrf.json"
    CSRF="$(json_value token < "$SMOKE_DIR/csrf.json")"
  fi
  curl --max-time 20 --fail-with-body -sS -u "$API_USER:$API_PASSWORD" -b "$SMOKE_DIR/cookies" -c "$SMOKE_DIR/cookies" \
    -H "X-CSRF-TOKEN: $CSRF" -H 'Content-Type: application/json' -X "$method" "$BASE_URL$path" "$@"
}
wait_status() {
  local expected="$1"
  for attempt in $(seq 1 240); do
    request GET "/api/v1/incidents/$INCIDENT_ID" > "$SMOKE_DIR/incident.json"
    if [ "$(json_value status < "$SMOKE_DIR/incident.json")" = "$expected" ]; then return; fi
    if [ "$(json_value status < "$SMOKE_DIR/incident.json")" = FAILED ]; then
      request GET "/api/v1/incidents/$INCIDENT_ID/analysis" >&2
      echo "Incident entered FAILED; inspect AI diagnostics above" >&2
      exit 1
    fi
    sleep 1
  done
  echo "Timed out waiting for incident status $expected; inspect $SMOKE_DIR" >&2
  exit 1
}
# 1. Ingest and persist an alert; correlation runs asynchronously through Kafka.
request POST /api/v1/alerts --data "{\"source\":\"local-monitor\",\"externalId\":\"$NONCE-1\",\"service\":\"$SERVICE\",\"environment\":\"dev\",\"severity\":\"WARNING\",\"message\":\"Simulated service timeout\",\"detectedAt\":\"$DETECTED\",\"errorFamily\":\"timeout\",\"correlationKey\":\"backend\"}" > "$SMOKE_DIR/alert1.json"
ALERT_ID="$(json_value id < "$SMOKE_DIR/alert1.json")"
INCIDENT_ID=""
for attempt in $(seq 1 240); do
  request GET '/api/v1/incidents?size=100' > "$SMOKE_DIR/incidents.json"
  INCIDENT_ID="$(python3 -c 'import json,sys; print(next((i["id"] for i in json.load(sys.stdin)["content"] if any(a["id"]==sys.argv[1] for a in i["alerts"])),""))' "$ALERT_ID" < "$SMOKE_DIR/incidents.json")"
  if [ -n "$INCIDENT_ID" ]; then break; fi
  sleep 1
done
if [ -z "$INCIDENT_ID" ]; then echo 'Incident correlation timed out' >&2; exit 1; fi
# 2. A distinct alert for the same service/environment/family/window joins it.
request POST /api/v1/alerts --data "{\"source\":\"local-monitor\",\"externalId\":\"$NONCE-2\",\"service\":\"$SERVICE\",\"environment\":\"dev\",\"severity\":\"WARNING\",\"message\":\"Second simulated timeout\",\"detectedAt\":\"$DETECTED\",\"errorFamily\":\"timeout\",\"correlationKey\":\"backend\"}" > "$SMOKE_DIR/alert2.json"
for attempt in $(seq 1 240); do
  request GET "/api/v1/incidents/$INCIDENT_ID" > "$SMOKE_DIR/incident.json"
  COUNT="$(python3 -c 'import json,sys; print(len(json.load(sys.stdin)["alerts"]))' < "$SMOKE_DIR/incident.json")"
  if [ "$COUNT" = 2 ]; then break; fi
  sleep 1
done
if [ "$COUNT" != 2 ]; then echo 'Second alert correlation timed out' >&2; exit 1; fi
request PATCH "/api/v1/incidents/$INCIDENT_ID/status" --data '{"status":"INVESTIGATING"}' > "$SMOKE_DIR/investigating.json"
request PATCH "/api/v1/incidents/$INCIDENT_ID/assign" --data '{"team":"platform-sre"}' > "$SMOKE_DIR/assigned.json"
# 3. Prepare context and asynchronously generate an advisory AI RCA.
request POST "/api/v1/incidents/$INCIDENT_ID/analysis" > "$SMOKE_DIR/analysis-request.json"
wait_status ROOT_CAUSE_IDENTIFIED
request GET "/api/v1/incidents/$INCIDENT_ID/analysis" > "$SMOKE_DIR/analysis.json"
# 4. Store an allowlisted recommendation. It never restarts a real service.
request POST "/api/v1/incidents/$INCIDENT_ID/remediations" --data "{\"title\":\"Dry-run service restart\",\"description\":\"Simulation only\",\"riskLevel\":\"HIGH\",\"expectedResult\":\"Simulated recovery\",\"steps\":[{\"actionType\":\"RESTART_SERVICE\",\"target\":\"$SERVICE\",\"parameters\":{\"service\":\"$SERVICE\"},\"rollback\":{\"actionType\":\"NO_ACTION\",\"parameters\":{}},\"timeoutSeconds\":30}]}" > "$SMOKE_DIR/remediation.json"
APPROVAL_ID="$(json_value approvalId < "$SMOKE_DIR/remediation.json")"
request GET /api/v1/approvals/pending > "$SMOKE_DIR/pending.json"
# 5. Approval triggers dry-run execution and simulated verification through Kafka.
request POST "/api/v1/approvals/$APPROVAL_ID/approve" --data '{"comments":"Approved for local dry-run simulation"}' > "$SMOKE_DIR/approval.json"
wait_status RESOLVED
request GET "/api/v1/incidents/$INCIDENT_ID/executions" > "$SMOKE_DIR/executions.json"
request GET "/api/v1/incidents/$INCIDENT_ID/remediations" > "$SMOKE_DIR/plans.json"
request GET "/api/v1/audit?size=100&correlationId=$INCIDENT_ID" > "$SMOKE_DIR/audit.json"
python3 - "$SMOKE_DIR" <<'PY'
import json,sys,pathlib
p=pathlib.Path(sys.argv[1]);incident=json.loads((p/'incident.json').read_text());execution=json.loads((p/'executions.json').read_text())[0]
assert incident['status']=='RESOLVED' and len(incident['alerts'])==2
assert execution['status']=='SUCCEEDED' and execution['verificationStatus']=='PASSED'
assert execution['logs']['simulated'] is True
print('PASS:',incident['incidentNumber'],incident['id'])
print('Two alerts -> AI RCA -> approval -> dry run -> verification PASSED -> RESOLVED')
print('Response artifacts:',p)
PY
