-- Additive only. V1 and V2 are already applied and must remain unchanged.
CREATE EXTENSION IF NOT EXISTS vector;
ALTER TABLE rca_reports ADD COLUMN structured_result JSONB;
ALTER TABLE rca_reports ADD COLUMN evidence_context JSONB;

CREATE TABLE incident_knowledge (
    incident_id UUID PRIMARY KEY REFERENCES incidents(id),
    incident_number VARCHAR(50) NOT NULL,
    incident_summary TEXT NOT NULL,
    symptoms JSONB NOT NULL,
    root_cause TEXT NOT NULL,
    resolution TEXT NOT NULL,
    successful_remediation JSONB NOT NULL,
    failed_remediation JSONB NOT NULL,
    affected_service TEXT NOT NULL,
    environment TEXT,
    severity VARCHAR(20) NOT NULL,
    resolution_duration_seconds BIGINT NOT NULL CHECK (resolution_duration_seconds >= 0),
    lessons_learned TEXT NOT NULL,
    searchable_text TEXT NOT NULL,
    simulated BOOLEAN NOT NULL,
    resolved_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE ai_documents (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL REFERENCES incidents(id),
    kind VARCHAR(20) NOT NULL CHECK (kind IN ('RUNBOOK','POSTMORTEM')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','APPROVED')),
    content JSONB NOT NULL,
    evidence_context JSONB NOT NULL,
    provider TEXT NOT NULL,
    model TEXT NOT NULL,
    created_by TEXT NOT NULL,
    approved_by TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    approved_at TIMESTAMPTZ,
    CHECK (status <> 'APPROVED' OR (kind = 'RUNBOOK' AND approved_by IS NOT NULL AND approved_at IS NOT NULL))
);
CREATE INDEX idx_ai_documents_incident ON ai_documents(incident_id);
CREATE TABLE knowledge_embeddings (
    source_type VARCHAR(20) NOT NULL CHECK(source_type IN ('INCIDENT','RCA','RUNBOOK')),
    source_id UUID NOT NULL,
    incident_id UUID NOT NULL REFERENCES incidents(id),
    provider TEXT NOT NULL,
    model TEXT NOT NULL,
    dimensions INTEGER NOT NULL CHECK(dimensions > 0 AND dimensions <= 4096),
    content_hash VARCHAR(64) NOT NULL,
    searchable_text TEXT NOT NULL,
    embedding VECTOR,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    error_code TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY(source_type,source_id,provider,model,dimensions),
    CHECK(embedding IS NULL OR vector_dims(embedding) = dimensions)
);
-- Exact cosine search initially; model/dimension filters prevent mixing vector spaces.
CREATE TABLE ai_requests (
    id UUID PRIMARY KEY,
    incident_id UUID REFERENCES incidents(id),
    correlation_id UUID,
    provider TEXT NOT NULL,
    model TEXT NOT NULL,
    capability VARCHAR(40) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL,
    responded_at TIMESTAMPTZ NOT NULL,
    latency_ms BIGINT NOT NULL,
    success BOOLEAN NOT NULL,
    error_code TEXT,
    input_tokens INTEGER,
    output_tokens INTEGER
);
CREATE INDEX idx_ai_requests_incident ON ai_requests(incident_id, requested_at);
