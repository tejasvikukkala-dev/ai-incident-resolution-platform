-- Additive operational context; applied V1-V4 remain unchanged.
CREATE TABLE deployments (
 id UUID PRIMARY KEY, service_id UUID NOT NULL REFERENCES services(id), version VARCHAR(200) NOT NULL,
 environment VARCHAR(100) NOT NULL, deployed_at TIMESTAMPTZ NOT NULL, commit_sha VARCHAR(64),
 pipeline_id VARCHAR(200), deployed_by VARCHAR(200) NOT NULL, status VARCHAR(30) NOT NULL CHECK(status IN ('SUCCEEDED','FAILED','ROLLED_BACK','IN_PROGRESS')),
 metadata JSONB NOT NULL DEFAULT '{}', created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_deployments_context ON deployments(service_id,environment,deployed_at DESC);
CREATE TABLE service_dependencies (
 id UUID PRIMARY KEY, source_service_id UUID NOT NULL REFERENCES services(id), target_service_id UUID NOT NULL REFERENCES services(id),
 dependency_type VARCHAR(30) NOT NULL CHECK(dependency_type IN ('HTTP','KAFKA','DATABASE','CACHE','EXTERNAL_API')),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), CHECK(source_service_id<>target_service_id), UNIQUE(source_service_id,target_service_id,dependency_type)
);
ALTER TABLE event_outbox ADD COLUMN trace_parent VARCHAR(100);
CREATE TABLE verification_jobs (
 execution_id UUID PRIMARY KEY REFERENCES execution_records(id), due_at TIMESTAMPTZ NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','COMPLETED')),
 trace_parent VARCHAR(100), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), completed_at TIMESTAMPTZ
);
CREATE INDEX idx_verification_jobs_due ON verification_jobs(due_at) WHERE status='PENDING';
