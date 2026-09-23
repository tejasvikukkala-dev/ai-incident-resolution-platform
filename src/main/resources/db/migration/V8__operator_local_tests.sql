-- New trusted origin registry. Existing AI plans, approvals and RCA evidence are untouched.
CREATE TABLE operator_local_tests (
 request_id UUID PRIMARY KEY,
 incident_id UUID NOT NULL UNIQUE REFERENCES incidents(id),
 plan_id UUID UNIQUE REFERENCES remediation_plans(id),
 initiated_by UUID NOT NULL REFERENCES users(id),
 reason TEXT NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON TABLE operator_local_tests IS 'Admin-created local execution subsystem tests; never an AI recommendation. Application workflow creates and binds each registry entry exactly once.';
