# Grounding implementation files

Created:
- src/main/java/com/incidentresolution/ai/model/MetricEvidence.java
- src/main/java/com/incidentresolution/ai/service/EvidenceManifest.java
- src/main/java/com/incidentresolution/ai/service/GroundingGate.java
- src/main/resources/db/migration/V7__ai_grounding_attempts.sql
- src/test/java/com/incidentresolution/EvidenceGroundingTest.java

Modified:
- src/main/java/com/incidentresolution/ai/model/AiContext.java
- src/main/java/com/incidentresolution/ai/model/RcaResult.java
- src/main/java/com/incidentresolution/ai/service/RcaValidator.java
- src/main/java/com/incidentresolution/ai/service/RagService.java
- src/main/java/com/incidentresolution/ai/service/AiTelemetry.java
- src/main/java/com/incidentresolution/ai/provider/OllamaAIProvider.java
- src/main/java/com/incidentresolution/ai/provider/OllamaClient.java
- src/main/java/com/incidentresolution/analysis/service/AnalysisServiceImpl.java
- src/main/java/com/incidentresolution/remediation/service/RemediationServiceImpl.java
- src/main/java/com/incidentresolution/approval/service/ApprovalServiceImpl.java
- src/main/java/com/incidentresolution/remediationexecution/control/ControlledRemediationService.java
- src/main/java/com/incidentresolution/remediationexecution/service/RemediationExecutionServiceImpl.java
- src/test/java/com/incidentresolution/AiSafetyTest.java
- src/test/java/com/incidentresolution/OllamaProviderTest.java
- src/test/java/com/incidentresolution/FoundationIT.java
- src/test/java/com/incidentresolution/ExecutionFailureTest.java

Evidence/report artifacts are in docs/phase6-grounding/ and docs/phase6-grounding-demo/. Previously recorded demo directories are hash-checked and preserved. V1–V6 are not modified. No frontend source or verification/execution policy thresholds changed.

## Behavior

The manifest is rebuilt solely from current operational evidence, in stable metric order, with values, units, windows/observation timestamp, source, threshold, availability and required flag. Missing observations are explicit null/availability=false; history cannot fill them. Invalid or conflicting source metadata fails before model use.

Structured evidenceAssessment must cover every manifest metric exactly once, with a Boolean supplied flag, exact observedValue and deterministic WITHIN_THRESHOLD/ABOVE_THRESHOLD/MISSING interpretation. JSON schema constrains evidence acknowledgment only; confidence and recommended actions are not prescribed. The server independently rejects missing, duplicated, conflicting or fabricated assessments and explicit contradictory absence claims in prose.

An RCA gets at most two model calls: original and one corrective grounding retry. Transport-level retries cannot multiply this. Corrective instructions identify contradictions; any confidence increase above the failed first response is rejected rather than clamped. Every grounding attempt retains exact raw model response, manifest and validation violations in an internal additive audit table; raw results are not exposed through normal APIs/metrics. A final grounding failure produces FAILED analysis/incident with GROUNDING_FAILED diagnostics, no successful RCA report, and no automatic retry loop.

The grounding gate blocks plan creation, approval and execution independently of incident lifecycle status. A failed attempt cannot be made executable by changing status alone. Historical remediation summaries remain available in compact form with simulation/provenance distinctions.

The prose checks are conservative pattern checks, not a proof of arbitrary natural-language truth. Structured numeric/availability/threshold assertions are deterministic. Model causal interpretations and recommendations still require human review and the unchanged policy engine.
