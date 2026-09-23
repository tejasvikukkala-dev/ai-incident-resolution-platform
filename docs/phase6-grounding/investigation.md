# Grounding defect investigation

Preserved source: ../phase6-capacity-demo/analysis.json, report b9b532a7-f832-4498-86c1-7e70d9d95186.

The exact supplied operational context contained memory value 0.17120361328125, unit ratio, threshold 0.9, status HEALTHY, source prometheus, seven samples, window 2026-09-17T15:21:20.372231Z–15:21:50.372231Z. Both summary and reasoning incorrectly said memory metrics were unavailable.

- Serialization/field naming: stored `operationalEvidence` has a valid `metric=memory`, numeric `value`, consistent unit and threshold, and observation timestamps. No missing/null memory field was found.
- Units: ratio, approximately 17.12% of the configured memory limit, not bytes or percentage points. No unit conversion was needed.
- Prompt construction: current evidence was supplied first, followed by deployments, historical context and evidence IDs. Availability was implicit in status/value rather than an explicit required acknowledgment. The old prompt did warn against invented/missing evidence.
- Structured parsing: it checked evidence-reference membership, safe action parameters and confidence range. It did not require memory to be assessed, compare reported availability/value to current measurements, or reject contradictory missing-evidence prose. The incorrect answer therefore passed.
- Ordering/RAG: approximately 5,534 serialized characters of current evidence and 4,367 of history in the preserved context. History included entire nested remediation response strings. This is a plausible distraction; it is not proven causal. New prompts use deterministic metric ordering, put the manifest first and repeat it at the end, and compact historical actions while retaining provenance/simulation labels and outcomes.
- Truncation: the old context was below its 18,000-character guard. The provider also rejected reported excessive prompt-token counts and length-terminated outputs. Read-only original telemetry confirms 4,888 input tokens and 527 output tokens, a successful completed response, and 34,409ms latency. This is below both the 6,500-token prompt guard and 8,192-token context window; there is no evidence of context exhaustion. Model attention cannot be reconstructed from stored telemetry.
- Qwen interpretation: the raw structured text contradicts the supplied measurement, consistent with a model grounding error. We cannot attribute it conclusively to attention, ordering or model size. Deterministic validation now prevents accepting that error regardless of its origin.

No old demo/RCA/plan data is rewritten. Confidence and action recommendations remain model outputs, never increased or forced. Verification thresholds and execution kill switches remain unchanged.
