# Phase 3 — implementation and verification

Provider-independent local AI, structured RCA, pgvector incident memory, RAG, draft runbooks/postmortems and human runbook approval. The existing incident model, approval policy, dry-run executor and simulated verification are preserved.

## File inventory

Source/configuration/documentation files only; Maven-generated `target/` output is excluded. No applied migration was edited.

### Created (26)

- `PHASE3-CHANGES.md`
- `scripts/phase3-demo.py`
- `src/main/java/com/incidentresolution/ai/config/AiProperties.java`
- `src/main/java/com/incidentresolution/ai/config/AiSchedulingConfig.java`
- `src/main/java/com/incidentresolution/ai/model/AiContext.java`
- `src/main/java/com/incidentresolution/ai/model/RcaResult.java`
- `src/main/java/com/incidentresolution/ai/provider/AIProvider.java`
- `src/main/java/com/incidentresolution/ai/provider/AiUnavailableException.java`
- `src/main/java/com/incidentresolution/ai/provider/EmbeddingProvider.java`
- `src/main/java/com/incidentresolution/ai/provider/OllamaAIProvider.java`
- `src/main/java/com/incidentresolution/ai/provider/OllamaClient.java`
- `src/main/java/com/incidentresolution/ai/provider/OllamaEmbeddingProvider.java`
- `src/main/java/com/incidentresolution/ai/service/AiTelemetry.java`
- `src/main/java/com/incidentresolution/ai/service/EvidenceSanitizer.java`
- `src/main/java/com/incidentresolution/ai/service/RagService.java`
- `src/main/java/com/incidentresolution/ai/service/RcaValidator.java`
- `src/main/java/com/incidentresolution/knowledge/controller/KnowledgeController.java`
- `src/main/java/com/incidentresolution/knowledge/messaging/IncidentResolvedListener.java`
- `src/main/java/com/incidentresolution/knowledge/service/AiDocumentService.java`
- `src/main/java/com/incidentresolution/knowledge/service/EmbeddingStore.java`
- `src/main/java/com/incidentresolution/knowledge/service/KnowledgeServiceImpl.java`
- `src/main/resources/db/migration/V3__ai_and_incident_memory.sql`
- `src/test/java/com/incidentresolution/AiSafetyTest.java`
- `src/test/java/com/incidentresolution/AiWebTest.java`
- `src/test/java/com/incidentresolution/LiveAiTest.java`
- `src/test/java/com/incidentresolution/OllamaProviderTest.java`

### Modified (12)

- `.env.example`
- `README.md`
- `compose.yml`
- `scripts/phase2-smoke.sh`
- `src/main/java/com/incidentresolution/analysis/dto/AnalysisResponse.java`
- `src/main/java/com/incidentresolution/analysis/entity/RcaReport.java`
- `src/main/java/com/incidentresolution/analysis/service/AnalysisServiceImpl.java`
- `src/main/java/com/incidentresolution/common/config/SecurityConfig.java`
- `src/main/java/com/incidentresolution/knowledge/service/KnowledgeService.java`
- `src/main/resources/application.yml`
- `src/test/java/com/incidentresolution/DomainRulesTest.java`
- `src/test/java/com/incidentresolution/FoundationIT.java`

### Removed (2)

- `src/main/java/com/incidentresolution/analysis/service/RcaAnalyzer.java`
- `src/main/java/com/incidentresolution/analysis/service/StubRcaAnalyzer.java`

The two removed classes were the obsolete deterministic RCA stub and its replaced boundary. `AIProvider` is the new provider-independent contract.

## Local installation

- Ollama 0.34.0 installed in `/Applications/Ollama.app`; models stored under `~/.ollama/models`.
- `qwen3:4b-instruct` (2.5 GB, model ID `0edcdef34593`) handles all generative capabilities.
- `nomic-embed-text:v1.5` (274 MB, model ID `0a109f422b47`) returns 768-dimensional embeddings.
- Native Apple M1 Pro GPU inference verified. PostgreSQL uses `pgvector/pgvector:0.8.2-pg16-bookworm`, retaining the existing PostgreSQL 16 volume.
- Pre-upgrade backup: `/tmp/incident-phase3-before.dump`. V1 and V2 hashes are unchanged; only V3 was applied.

## Verified live RAG scenario

- Historical incident: `7f6ce011-f51b-4168-b56d-238682c8ef6e`.
- New incident: `5245f715-3b83-4528-910a-a5c2943894a3`.
- Historical similarity: `0.9709153939405463`.
- The new RCA cites historical evidence IDs and stores three similar incidents plus one approved runbook in its supplied context.
- Both incidents reached RESOLVED through approved SCALE_DEPLOYMENT dry runs and simulated PASSED verification. Both have knowledge records.
- Draft runbook generation, separate runbook approval and postmortem generation succeeded.
- Response artifacts: `/var/folders/f8/pdkdvxgj3vs5wltp7vfk_0t40000gn/T/incident-phase3-4jtphbe3`.
- Demo log: `/tmp/phase3-demo-final.log`.

## Architecture and limits

See [README](README.md) for the complete endpoint list, configuration, migration design, failure/reindex recovery and exact run/test commands. The direct Ollama HTTP adapter preserves the existing Boot dependency stack; no Spring AI dependency upgrade was necessary. AI calls do not hold incident database locks. AI telemetry stores metadata only. Knowledge capture is transactional; embeddings are queued and retried independently.

All recommendations require human approval. All infrastructure execution and verification remain simulated. Model confidence is not calibrated probability; a high score does not establish a diagnosis. RAG results and generated documents need review. Context size and generation output are deliberately bounded. Exact vector search, local query caching and synchronous document endpoints target local development.

The initial live runbook timeout was corrected by compacting timeline context and requesting shorter structured document sections. A sparse-alert regression also exposed overlong RCA output; the Ollama schema now caps RCA text and evidence/action/data-request lists. Rejected responses remain recorded as failed attempts, with no fabricated RCA persisted. The pre-existing Flyway/PostgreSQL tested-version warning remains non-blocking. No frontend, real Kubernetes/SSH execution, AWS deployment, production auto-remediation or Prometheus/Grafana integration was added.

## Build and test results

- Final `-Pintegration clean verify`: **57 passed** (47 unit/controller/provider tests + 10 Docker integration tests); zero failures/errors. The optional live test was intentionally skipped in this run.
- Separate `LIVE_AI_TEST=true -Dtest=LiveAiTest test`: **1 passed**, zero failures/errors/skips. Real Qwen RCA and nomic embeddings were exercised.
- Full live RAG demo: **PASS**, including RCA, approved runbook context, postmortem, similarity retrieval, approved dry-run scaling, resolution and knowledge capture.
- Test logs: `/tmp/phase3-release-tests.log`, `/tmp/phase3-release-live.log`.
- Final application: PID `21216`, stable JAR `/tmp/incident-resolution-phase3-release.jar`, log `/tmp/phase3-release-app.log`.
- PostgreSQL, Redis and Kafka remain running in Docker; Ollama remains running natively.

Useful commands (see README for environment setup):

```sh
export PATH="$HOME/.docker/bin:/Applications/Ollama.app/Contents/Resources:$PATH"
export DOCKER_HOST="unix://$HOME/.docker/run/docker.sock"
docker compose up -d --wait
# In a separate terminal, if not already running:
ollama serve
# In the application terminal:
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
# Live demo:
python3 scripts/phase3-demo.py
```

The app and Ollama are already running at completion; avoid starting duplicate servers on the same ports.

The original two-alert smoke script also passed on the final bounded RCA implementation: incident `66d56137-60f0-4d84-af35-ce551c8dc0d6` (`INC-548936CD-7065-48CB-BF33-AA50AB723571`) reached RESOLVED with simulated PASSED verification. Log: `/tmp/phase3-phase2-release.log`.

Release-build repeatability check also passed: historical incident `c7172413-9be8-4b46-9466-d30017cb7085`, new incident `133f7ea9-1fbe-49fd-86aa-1b49a3febaaa`. Responses: `/var/folders/f8/pdkdvxgj3vs5wltp7vfk_0t40000gn/T/incident-phase3-w7r5gnop`; log: `/tmp/phase3-release-demo.log`.

The separate live-provider test was rerun after the RCA budget fix and passed (`/tmp/phase3-release-live.log`). Final automated test XML reports are preserved in `/tmp/phase3-test-reports`; complete unit/integration output is in `/tmp/phase3-release-tests.log`.

Final clean packaging succeeded (`/tmp/phase3-clean-package.log`); the delivered `target/incident-resolution-0.1.0-SNAPSHOT.jar` contains zero duplicate generated class files. Health and readiness were both UP at handoff. V1/V2 hashes were checked again and remain unchanged. There are no unresolved startup/build failures; earlier rejected model attempts remain in telemetry as expected.
