# AI / RAG architecture

AIProvider exposes analysis, summary, recommendation, runbook and postmortem capabilities. EmbeddingProvider
is separate. The implemented runtime adapters are Ollama with Qwen3 4B Instruct and nomic-embed-text (768 dimensions).
RCA context contains linked alerts, timeline, measured current evidence, recent deployment correlations,
immediate dependencies, and threshold-filtered historical vector matches. History supports hypotheses; it is
not proof about current metrics or a deployment's causality.

A deterministic evidence manifest records metric, value, unit, observation window/source/threshold and
availability. The response must assess every metric. Server validation rejects invented/missing/conflicting
measurements and unsupported action parameters. One corrective grounding retry may not increase confidence.
Both failed attempts are retained for restricted debugging/audit; a second contradiction fails the job and
blocks an executable recommendation. Do not export raw prompts as metric labels or unredacted traces.

Resolved eligible incidents produce content-hashed knowledge and embeddings. Model/dimension changes require
versioned re-embedding and a reviewed migration; never mix vector spaces. Runbooks start as DRAFT and require
human approval before trusted retrieval. Postmortems remain advisory generated documents.

## Provider configuration contract

| Selection | Status | Configuration |
|---|---|---|
| ollama | Implemented, local live RCA verified | AI_PROVIDER, AI_MODEL, OLLAMA_BASE_URL |
| openai | Planned adapter; not selectable at runtime yet | OPENAI_API_KEY secret, AI_MODEL, reviewed endpoint |
| anthropic | Planned adapter; not selectable at runtime yet | ANTHROPIC_API_KEY secret, AI_MODEL, reviewed endpoint |
| gemini | Planned adapter; not selectable at runtime yet | GEMINI_API_KEY secret, AI_MODEL, reviewed endpoint |

The configuration schema/template reserves these secret references, but selecting an unimplemented provider
fails startup instead of silently using another model. Adding a hosted adapter must preserve all validation,
grounding, telemetry and approval boundaries; require data-residency review and mock contract tests before
sending operational data off-network. Private model hosting remains the default; no hosted AI call is made in Phase 7.

**AI is advisory. Policy + human approval + execution controls authorize actions.**

## Offline evaluation

Run `./mvnw -Dtest=EvidenceGroundingTest,EvidenceWindowTest,AiSafetyTest test`.
The fixtures exercise the validator with supplied and missing telemetry, contradictory
measurements, historical citations and malformed responses. Each expected acceptance
or refusal must match. A history-only answer cannot justify action on the current incident.
The first and latest 29 timeline entries and alerts share the same selection rule as their
citation catalog. Free text is redacted before embedding and truncation. Redaction is
best effort and does not remove previously stored data.

These tests measure validation behavior. To assess diagnostic accuracy separately, freeze
a labeled set of incidents, record model and prompt versions, and score correct diagnoses
over all cases, reporting abstentions separately. Never execute evaluation recommendations.
