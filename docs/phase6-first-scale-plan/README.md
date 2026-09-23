# First real scale plan — preparation only

Plan `b8d704e7-9999-4edc-8896-5e1de5d4caf2` was created using POST /api/v1/incidents/2a38feeb-f4a6-4af7-bdc0-984bb934aad0/remediations, after alert ingestion, Kafka correlation and genuine Ollama analysis. No direct database changes or Kubernetes workload mutations were performed.

- Target: docker-desktop, https://127.0.0.1:50540, incident-demo/demo-service, 1 → 2 replicas.
- Restricted identity: system:serviceaccount:incident-demo:incident-remediator.
- Deployment UID: 34d8085f-1cde-4a8f-aede-49433f669ff4; generation 1; captured resourceVersion 11630.
- Risk: MEDIUM, operator-selected for the bounded local test; AI assessed the healthy incident itself as LOW risk.
- AI: qwen3:4b-instruct, NO_ACTION, confidence 0.20. No fault or capacity shortage was observed. The scale plan is an operator-requested test, not an AI recommendation.
- Policy: DENY: KILL_SWITCH_DISABLED and INSUFFICIENT_AI_CONFIDENCE.
- Human approval: 0f644779-6720-44c3-b8fd-347e7ffe0b88, PENDING, never approved.
- Approval binding expired 2026-09-17T01:25:19.858043Z. It must not be reused. No approval lifetime or confidence policy was relaxed.
- Idempotency key: edb2babc-c2b7-4b50-b657-885131ba5c48, uniquely associated in PostgreSQL with this plan/control/approval record.
- Binding hash: 65f4155fdd7d9d040a6a03f3546cf9b243489c6e833a779e51e15e582d695490. Binds target UID/generation, parameters, identity, endpoint, AI report/confidence, thresholds, rollback information and policy configuration. Idempotency key is associated through the same unique control row, not included in the hash itself.
- Distributed lock key: remediation:workload:docker-desktop:incident-demo:demo-service. Not acquired during preparation.
- Snapshot: review.json contains the captured planning/approval snapshot. Execution preSnapshot remains null; fresh state must be captured and revalidated before any future operation.
- Rollback: restore captured replica count 1 only under valid workload-revision checks; wait for readiness and verify Prometheus evidence. Failure or insufficient evidence must not resolve the incident.
- REMEDIATION_ENABLED=false; persistent emergencyStop=true; realExecutionEnabled=false. Runtime provider=kubernetes permits restricted read-only planning; repository default remains simulated.
- Zero execution records. No execution due time, operation start, scaling or pod restart.

## Monitoring

Prometheus job kubernetes-demo-service, target host.docker.internal:18091. Preparation baseline is retained in preparation-baseline.json. Required 30-second window, 30-second settling time; thresholds unchanged. Error ratio <=0.01, histogram p95 latency <=0.5 seconds, CPU/declared CPU limit <=0.85, process RSS/declared memory limit <=0.90. Missing required evidence is INSUFFICIENT_DATA, never PASSED. Pod-restart and Kafka-lag verification queries remain optional/unavailable; no values were invented.

Credentials are short-lived. They expired during an overnight approval-tool pause and were renewed for read-only verification; monitoring fails closed on expiry. Planning snapshots and monitoring baselines are timestamped evidence, not indefinite guarantees of readiness. Final human approval alone cannot override the independent low-confidence denial or stale approval.

## Files

This directory contains API request/response evidence. No Java, frontend, migration or verification-policy source changes were needed for plan preparation. Private service-account token files were renewed, monitoring setup/baseline evidence refreshed, and the backend was restarted with the kill switch still disabled.
