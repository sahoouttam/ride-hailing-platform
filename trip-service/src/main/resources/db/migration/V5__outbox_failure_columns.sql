ALTER TABLE outbox_event
    ADD COLUMN IF NOT EXISTS failed_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS failure_reason VARCHAR(1000);

DROP INDEX IF EXISTS idx_outbox_event_unpublished;

CREATE INDEX IF NOT EXISTS idx_outbox_event_pending
    ON outbox_event (created_at)
    WHERE published_at IS NULL AND failed_at IS NULL;