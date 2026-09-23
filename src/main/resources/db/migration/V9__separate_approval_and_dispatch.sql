-- Approval alone is never a dispatch authorization. Existing pending work is not armed.
ALTER TABLE controlled_remediations ADD COLUMN binding_version INTEGER NOT NULL DEFAULT 1;
ALTER TABLE controlled_remediations ADD COLUMN bound_plan_version INTEGER;
ALTER TABLE controlled_remediations ADD COLUMN dispatch_requested_at TIMESTAMPTZ;
ALTER TABLE controlled_remediations ADD COLUMN dispatch_requested_by UUID REFERENCES users(id);
CREATE TABLE approval_review_history (
 id UUID PRIMARY KEY,
 approval_id UUID NOT NULL REFERENCES approval_requests(id),
 event_type VARCHAR(40) NOT NULL,
 actor_id UUID NOT NULL REFERENCES users(id),
 occurred_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 comments TEXT NOT NULL,
 snapshot JSONB NOT NULL
);
CREATE INDEX idx_approval_review_history ON approval_review_history(approval_id,occurred_at);
CREATE TRIGGER approval_review_append_only BEFORE UPDATE OR DELETE ON approval_review_history
FOR EACH ROW EXECUTE FUNCTION reject_history_mutation();
