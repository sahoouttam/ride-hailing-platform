ALTER TABLE outbox_event
    ADD COLUMN sequence_no BIGINT GENERATED ALWAYS AS IDENTITY;

CREATE UNIQUE INDEX uq_outbox_event_sequence_no ON outbox_event (sequence_no);

DROP INDEX IF EXISTS idx_outbox_event_pending;
CREATE INDEX idx_outbox_event_pending
    ON outbox_event (sequence_no)
    WHERE published_at IS NULL AND failed_at IS NULL;