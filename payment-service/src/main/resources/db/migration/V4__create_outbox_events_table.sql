CREATE TABLE outbox_event (
    id               UUID            PRIMARY KEY,
    sequence_no      BIGINT          GENERATED ALWAYS AS IDENTITY,
    topic            VARCHAR(128)    NOT NULL,
    message_key      VARCHAR(128)    NOT NULL,
    event_type       VARCHAR(128)    NOT NULL,
    payload          TEXT            NOT NULL,
    created_at       TIMESTAMPTZ     NOT NULL,
    published_at     TIMESTAMPTZ,
    failed_at        TIMESTAMPTZ,
    failure_reason   VARCHAR(1000)
);

CREATE UNIQUE INDEX uq_outbox_event_sequence_no ON outbox_event (sequence_no);

CREATE INDEX idx_outbox_event_pending
    ON outbox_event (sequence_no)
    WHERE published_at IS NULL AND failed_at IS NULL;