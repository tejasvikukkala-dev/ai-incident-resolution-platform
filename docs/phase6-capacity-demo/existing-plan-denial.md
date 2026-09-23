# Preserved first-plan denial

Existing plan: b8d704e7-9999-4edc-8896-5e1de5d4caf2.
Approval: 0f644779-6720-44c3-b8fd-347e7ffe0b88.

Recorded policy decision remains DENY, with every recorded reason:
1. KILL_SWITCH_DISABLED: REMEDIATION_ENABLED=false and persistent emergencyStop=true independently prevent execution.
2. INSUFFICIENT_AI_CONFIDENCE: genuine Qwen RCA confidence 0.20 is below the policy minimum 0.50. It recommended NO_ACTION because the workload was healthy.

Additional execution gates: human approval is PENDING (never approved); its binding expired at 2026-09-17T01:25:19.858043Z, producing STALE_APPROVAL on validation. No execution was queued or performed. MEDIUM risk is valid and was not a denial reason. Target/allowlists/replica bounds passed at the preceding inspection.

The policy decision is DENY while the control workflow state is AWAITING_APPROVAL; this documentation does not rewrite either state. The old incident, RCA, plan, approval, confidence and control record must remain unchanged. A separate incident is required for actual measured load pressure.

With REMEDIATION_ENABLED=false the same policy necessarily returns DENY even for a well-supported new recommendation. This demo must not disable that guard to obtain REQUIRE_APPROVAL.
