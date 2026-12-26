CREATE TABLE ledger_transactions (
    id         UUID PRIMARY KEY,
    payment_id UUID NOT NULL REFERENCES payments (id),
    posted_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_ledger_tx_payment_id ON ledger_transactions (payment_id);