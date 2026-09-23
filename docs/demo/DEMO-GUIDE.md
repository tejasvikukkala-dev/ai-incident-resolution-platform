# 10–15 minute demonstration

Use local/dev with REMEDIATION_PROVIDER=simulated and REMEDIATION_ENABLED=false. Keep the retained Phase 6
workload unchanged. Verify the System Health control flags before starting. Models should already be downloaded;
model warm-up and fresh embedding generation may exceed the presentation slot. Prepare a recorded fallback;
never edit confidence, force SCALE_DEPLOYMENT or fabricate evidence to make a presentation succeed.

## Preparation

1. Follow the root README to start local infrastructure, backend, frontend and Ollama.
2. Review `docs/phase6-grounding-demo/README.md` (honest AI outcome) and the
   [real operator execution report](../phase6-first-real-execution/README.md).
3. Open Dashboard, Incident Details, Approvals, Audit, System Health and Grafana in tabs. Use only genuine
   [existing screenshots](../screenshots/README.md) if a service is unavailable; label recorded/live views.
4. For a fresh disposable simulation, `python3 scripts/phase3-demo.py` drives the AI/knowledge flow using
   environment-supplied local credentials. Read its output and stop on a denied recommendation; it does not
   authorize real infrastructure actions. The current real Kubernetes execution is never rerun by this guide.

## Presentation timeline

| Minutes | Demonstration | What to explain |
|---|---|---|
| 0–2 | Dashboard, inject two related alerts using the API/script, open resulting incident | Source-scoped deduplication, five-minute correlation, linked alerts/timeline |
| 2–4 | Operational evidence, deployment context, historical similarity | Real measured windows vs missing data; temporal deployment correlation is not causation |
| 4–7 | Run AI Analysis or inspect recorded grounded RCA | Evidence manifest, current/history separation, supporting IDs, confidence and additional data |
| 7–9 | Recommendation and policy review | Allowlisted structured actions only; low confidence may legitimately yield NO_ACTION / DENY |
| 9–11 | Approval and separate execution review | Immutable binding/expiry, audited renewal, actor/time; approval alone cannot enqueue real execution |
| 11–13 | Show recorded local operator 1→2 execution and full verification evidence | Restricted SA, snapshot, Redis lease, durable intent, 30s settling + 30s verification; rollback only if required |
| 13–15 | Audit, resolved incident, knowledge/runbook view | Explain ordinary resolved-incident knowledge and draft approval; operator test is deliberately excluded from AI memory |

## Verified real-action segment (recorded, not replayed)

The actual execution ID is `28792470-11b6-44cf-8de2-6b518efb3520`. It was explicitly
OPERATOR_INITIATED_LOCAL_TEST, not AI-selected remediation. `incident-demo/demo-service` changed 1 → 2,
both Ready, all four mandatory Prometheus checks passed, incident resolved, then kill switch was restored off.
Display `docs/phase6-first-real-execution/preflight-immediately-before-dispatch.json`, `execution-final.json`,
`audit-final.json` and `control-final.json`. These prove the pipeline without authorizing another action.
A future live repeat needs fresh operator approval, current replicas/revision, current credentials, real monitoring,
new bound plan, policy and approval, and explicit dispatch; this guide supplies no enable/execute command.

## Safety scenario

Show the preserved grounded AI incident from `docs/phase6-grounding-demo/`: NO_ACTION, confidence 0.30, DENY.
Explain that a correct refusal is a successful safety outcome. Grounding failure also blocks recommendations,
allows at most one corrective retry and preserves raw output for restricted audit. Do not reinterpret the
operator test as an AI success or claim a rollback happened during the successful 1→2 test.

If a dependency is down: show graceful health degradation and failed/retryable analysis; preserve incident data.
Avoid submitting another real action to recover a demo. Use recorded evidence transparently.
