-- Extend review state without changing any already-applied migration or existing data.
ALTER TABLE ai_documents DROP CONSTRAINT ai_documents_status_check;
ALTER TABLE ai_documents ADD CONSTRAINT ai_documents_status_check CHECK(status IN ('DRAFT','APPROVED','REJECTED'));
ALTER TABLE ai_documents ADD COLUMN rejected_by TEXT;
ALTER TABLE ai_documents ADD COLUMN rejected_at TIMESTAMPTZ;
ALTER TABLE ai_documents ADD COLUMN review_comments TEXT;
ALTER TABLE ai_documents ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now();
