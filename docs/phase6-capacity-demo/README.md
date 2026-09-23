# Phase 6 capacity demo — stopped without remediation

## Original denied plan preserved

See [every original denial reason](existing-plan-denial.md). API review responses before and after this experiment are equal. No change was made to the original plan, confidence, approval or control record. Its policy remains DENY (KILL_SWITCH_DISABLED, INSUFFICIENT_AI_CONFIDENCE), with pending, expired human approval.

## New normal application workflow

Incident: INC-8BD506AA-691F-4AA1-89CE-802CB97C9B15 (`f36036a9-991f-4e17-9f0f-1335318b469a`), status ROOT_CAUSE_IDENTIFIED.
Alert: c89ab247-fb5e-4c19-8786-45923921366a.
RCA: b9b532a7-f832-4498-86c1-7e70d9d95186, actual Ollama qwen3:4b-instruct.

A local bounded HTTP load Job sent ordinary /work requests through the demo-service Kubernetes Service. It completed after 290 seconds, with 105951 HTTP 200 responses and 22 client transport failures; the offered cap was 600 requests/sec, actual average approximately 365 successful requests/sec. No demo-service replicas, code, configuration, pod or revision was changed. The generator's 500m CPU/64Mi cap plus the unchanged target's 250m CPU/128Mi cap bound resource consumption. No degraded-mode injection was used.

Real Prometheus CPU/CPU-limit ratio reached 0.884024798346777 (88.40%), exceeding the unchanged 0.85 threshold. Alert ingestion used this measurement and described the synthetic load honestly. Kafka correlation created a separate incident; the application collected real evidence and RAG and invoked fresh RCA. Error ratio remained 0%; maximum p95 latency supplied was about 47.54ms; memory was healthy at 17.12% or less during the captured alert window. This establishes CPU pressure, not proof that scaling is necessary or would resolve it.

## Independent RCA preserved

Recommendation: NO_ACTION.
Confidence: 0.3 (policy minimum 0.50).
AI risk: LOW.
Root cause: Undetermined. Hypothesis: CPU limit of 0.25 cores may be insufficient for sustained load; no evidence of consumer lag or message processing failure.

The model found insufficient current evidence for scaling/restart. It did not mistake historical consumer incidents for observed Kafka lag. Three historical simulated incidents were supplied, similarities 84.31%, 82.69%, 82.64%; all were labeled simulated and not causal proof. No recent deployment records or declared dependencies existed for this service; empty context was preserved rather than seeded with a fictional change.

Known RCA quality defect: summary/reasoning incorrectly says memory evidence was unavailable, although the supplied context contains healthy measured memory. The raw result is retained unchanged. Optional pod-restart/Kafka-lag query evidence was unavailable; absence was not converted to zero.

## Final execution gate

No new remediation plan, human approval or idempotency key was issued because the AI recommended NO_ACTION. The existing production RemediationPolicyEngine was also invoked in a standalone read-only diagnostic (no Spring workers/database mutations) for the operator's hypothetical SCALE_DEPLOYMENT 1→2 candidate, using the real 0.30 confidence and fresh restricted Kubernetes snapshot. This is a diagnostic assessment, not a persisted plan approval or execution.

Candidate risk: MEDIUM; decision: DENY; complete reasons: KILL_SWITCH_DISABLED and INSUFFICIENT_AI_CONFIDENCE. REMEDIATION_ENABLED=false, emergencyStop=true, realExecutionEnabled=false. No REQUIRE_APPROVAL result was manufactured.

Context docker-desktop; endpoint https://127.0.0.1:50540.
Identity system:serviceaccount:incident-demo:incident-remediator.
Target incident-demo/demo-service; UID 34d8085f-1cde-4a8f-aede-49433f669ff4; generation 1; resourceVersion 11630; existing rollout revision 1. Current desired/available replicas 1/1, candidate replicas 2. Namespace/workload/service allowlists and 1–5 replica bounds/delta <=2 pass. No execution lock was acquired.

Rollback design for any future separately justified and approved scale: restore captured 1 replica only under revision/concurrency safeguards, wait for readiness, then verify actual Prometheus evidence. No rollback was needed, attempted or marked successful here.

## Monitoring recovery and verification baseline

baseline-before-load.json records all four required baseline windows. baseline-after-load.json records post-load recovery: error ratio 0, p95 0.0475 seconds, CPU ratio 0.04253866666667818, process RSS/memory-limit ratio 0.169891357421875. Target UP with complete 7-sample/30-second evidence. Thresholds remain error <=0.01, latency <=0.5 seconds, CPU <=0.85, memory <=0.90; 30-second settling plus 30-second verification window. Missing required evidence never passes. Recovery occurred after the bounded generator stopped, not through remediation.

## Evidence files and changes

This directory contains the original denial documentation, two resource-bounded load Job manifests, client logs/Job completion state, actual Prometheus observations, API alert/incident/RCA responses, RAG evidence, original-plan preservation checks and final read-only policy result. The first pod-pinned trial and first Service trial are retained separately, including their no-breach results.

No Java/frontend source, applied migration, application policy or confidence threshold changed. Short-lived private local credentials were renewed for inspection/monitoring; monitoring evidence files were refreshed. Temporary local load Jobs were the only new Kubernetes workloads. No SCALE_DEPLOYMENT, RESTART_POD or other remediation was executed. No additional trial is running.
