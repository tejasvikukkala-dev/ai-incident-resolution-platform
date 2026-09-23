-- Additive audit evidence; old RCA/demo records are not rewritten.
CREATE TABLE ai_grounding_attempts (
 id UUID PRIMARY KEY,
 incident_id UUID NOT NULL REFERENCES incidents(id),
 correlation_id UUID NOT NULL,
 provider VARCHAR(100) NOT NULL,
 model VARCHAR(200) NOT NULL,
 attempt_number INTEGER NOT NULL CHECK (attempt_number BETWEEN 1 AND 2),
 status VARCHAR(40) NOT NULL CHECK (status IN ('GROUNDED','GROUNDING_FAILED')),
 evidence_manifest JSONB NOT NULL,
 raw_model_result TEXT NOT NULL,
 violations JSONB NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ai_grounding_incident ON ai_grounding_attempts(incident_id, created_at);
COMMENT ON TABLE ai_grounding_attempts IS 'Append-only internal debugging evidence; raw model output is not exposed by public API or metrics.';
