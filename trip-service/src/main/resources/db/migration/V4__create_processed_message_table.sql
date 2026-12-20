CREATE TABLE processed_message (
    message_id                   UUID           PRIMARY KEY,
    processed_at                 TIMESTAMPTZ    NOT NULL
);