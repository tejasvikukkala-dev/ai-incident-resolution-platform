CREATE INDEX idx_outbox_pending_aggregate ON event_outbox(aggregate_id, sequence)
WHERE published_at IS NULL;
