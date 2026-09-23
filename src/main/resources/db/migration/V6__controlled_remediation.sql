-- Additive: preserve all applied V1-V5 migrations and legacy execution enums.
CREATE TABLE controlled_remediations (
 id UUID PRIMARY KEY,
 plan_id UUID NOT NULL UNIQUE REFERENCES remediation_plans(id),
 incident_id UUID NOT NULL REFERENCES incidents(id),
 approval_id UUID NOT NULL UNIQUE REFERENCES approval_requests(id),
 execution_id UUID UNIQUE REFERENCES execution_records(id),
 idempotency_key UUID NOT NULL UNIQUE,
 state VARCHAR(40) NOT NULL CHECK (state IN ('REQUESTED','POLICY_CHECKED','AWAITING_APPROVAL','APPROVED','EXECUTING','VERIFYING','SUCCEEDED','FAILED','ROLLING_BACK','ROLLED_BACK','ROLLBACK_FAILED','DENIED')),
 environment VARCHAR(100) NOT NULL,
 workload_key VARCHAR(500) NOT NULL,
 command JSONB NOT NULL,
 approved_snapshot JSONB NOT NULL,
 pre_snapshot JSONB,
 post_snapshot JSONB,
 binding_hash VARCHAR(64) NOT NULL,
 approved_at TIMESTAMPTZ,
 approval_expires_at TIMESTAMPTZ NOT NULL,
 operation_started_at TIMESTAMPTZ,
 due_at TIMESTAMPTZ,
 rollback_started_at TIMESTAMPTZ,
 rollback_due_at TIMESTAMPTZ,
 verification JSONB,
 rollback_result JSONB,
 policy JSONB NOT NULL,
 failure_code VARCHAR(100),
 lock_token UUID,
 trace_parent VARCHAR(100),
 release_safe BOOLEAN NOT NULL DEFAULT true,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- Durable fence remains even if a Redis lease expires after an uncertain API outcome.
CREATE UNIQUE INDEX ux_controlled_active_workload ON controlled_remediations(workload_key) WHERE release_safe=false;
CREATE INDEX idx_controlled_work_pending ON controlled_remediations(state,due_at);
CREATE TABLE remediation_control (
 singleton BOOLEAN PRIMARY KEY DEFAULT true CHECK(singleton),
 emergency_stop BOOLEAN NOT NULL DEFAULT true,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO remediation_control(singleton,emergency_stop) VALUES(true,true);
