# RCA grounding fix and fresh live demo

## Outcome

The original failed/denied demo and RCA are preserved exactly. The final read-only comparison confirmed the old RCA response is unchanged and all 46 preserved evidence files retain their hashes. No Kubernetes remediation was executed; demo-service is still one ready replica at generation/revision 1, resourceVersion 11630.

New incident `61c531a5-700d-4019-a433-4d8f8023cbb6` completed a genuine Qwen RCA using real Prometheus measurements and historical RAG. It passed grounding on the first model response: all six manifest assessments matched, zero violations, no corrective retry. The model independently recommended NO_ACTION at confidence 0.30. No remediation plan, approval or idempotency key was created.

## Before/after

Before: the preserved RCA stated memory evidence was unavailable even though memory value 0.17120361328125, ratio, threshold 0.9 and valid timestamps were supplied. The original validator checked references but not availability assertions. Original telemetry: 4888 prompt tokens / 527 response tokens, 34409ms, completed successfully; context exhaustion is not supported by the evidence.

After: the model explicitly reported memory supplied=true, observedValue=0.16925048828125, WITHIN_THRESHOLD. CPU, latency and error ratio were also recognized. Kafka-lag and pod-restarts were explicitly supplied=false, observedValue=null, MISSING. The narrative no longer falsely declares memory missing.

New telemetry: 5637 prompt tokens / 835 response tokens, 49666ms, first attempt GROUNDED. Raw model text, full manifest and empty violations are retained in the internal ai_grounding_attempts audit table and grounding-audit.json.

RCA summary: CPU utilization breached threshold at 0.85 during a load ramp, while HTTP error rate and latency remained stable. Kafka lag and pod restarts are unavailable. No evidence of consumer exhaustion or instability. Root cause undetermined.

Probable root cause: Undetermined. Hypothesis: CPU limit mismatch or inefficient processing in a single replica under high load; no evidence of consumer lag or pod instability.

## Actual evidence used in RCA

| Metric | Value | Unit | Threshold | Available |
|---|---:|---|---:|---|
| cpu | 0.850541502766855 | ratio | 0.85 | True |
| memory | 0.16925048828125 | ratio | 0.9 | True |
| latency | 0.0475 | seconds | 0.5 | True |
| http-error-rate | 0 | ratio | 0.01 | True |

The CPU observation crossed the unchanged 85% threshold under bounded normal /work traffic routed through the Kubernetes Service. This is capacity pressure, not proof that scaling would solve an incident. The AI did not claim historical consumer failures were current facts. 3 historical matches were retrieved; their full provenance, scores and simulation flags are in rag-evidence.json. No recent deployment records existed for the target; no fictitious deployment was seeded.

The local generator completed after 290 seconds, with 95,232 HTTP 200 responses and 27 client transport failures. It was capped at 600 offered requests/sec, 16 clients, 500m CPU and 64Mi memory; the unchanged target retained its 250m CPU and 128Mi cap. No synthetic-error mode, thresholds, confidence, service replicas or target code were manipulated.

## Policy and final gate

AI risk assessment: LOW. The operator's hypothetical SCALE_DEPLOYMENT 1→2 candidate was assessed as MEDIUM risk by the same existing production policy class in a read-only diagnostic, not a persisted plan approval. Result DENY; complete reasons KILL_SWITCH_DISABLED and INSUFFICIENT_AI_CONFIDENCE (0.30 < 0.50).

REMEDIATION_ENABLED=false; persistent emergencyStop=true; realExecutionEnabled=false. Keeping this switch false necessarily prevents REQUIRE_APPROVAL under the existing engine; it was not relaxed. The new grounding gate passes this grounded RCA but does not override confidence, human approval or execution controls.

Restricted identity: system:serviceaccount:incident-demo:incident-remediator. Context docker-desktop, endpoint https://127.0.0.1:50540. Namespace/deployment incident-demo/demo-service. Current replicas 1, hypothetical proposed replicas 2. No execution lock acquired, execution record, scaling, restart or rollback. A future approved scale would capture state, enforce revision/bounds and restore captured replicas on failed verification; none is authorized here.

## Post-load baseline

Prometheus target UP with complete 7-sample/30-second windows. Maximums after load stopped:
- http-error-rate: 0.0 (threshold 0.01).
- latency: 0.0475 (threshold 0.5).
- cpu: 0.04322831811213209 (threshold 0.85).
- memory: 0.168304443359375 (threshold 0.9).

This recovery followed the generator stopping and is not attributed to remediation. Verification thresholds, required checks and 30-second settling/observation windows are unchanged. Missing required evidence cannot pass.

## Tests/build/migration

- Backend Maven verify: 171 passed, 1 optional live-AI test skipped, no failures/errors (149 unit tests including the skip, 23 Testcontainers integration tests).
- New grounding suite: 19 cases; integration coverage also proves raw-result persistence, no RCA/plan/approval/execution on final failure, and rejection of an already-pending approval after grounding failure.
- Frontend: 13 tests passed; production build passed; pre-existing >500kB bundle warning remains.
- Live Qwen scenario: grounding passed on attempt 1, all supplied metrics acknowledged; independent NO_ACTION recommendation retained.
- Additive Flyway V7 applied successfully. V1–V6 checksums unchanged.
- Application health UP; old evidence preserved.

Implementation details, investigation, limits and every source file changed are listed in ../phase6-grounding/changes.md and ../phase6-grounding/investigation.md. Raw audit data is internal and is not returned by normal APIs or exposed in Prometheus labels. Deterministic structural assertions are exact; narrative contradiction detection is conservative pattern matching, not proof of arbitrary causal claims. Human review and existing execution policy remain mandatory.
