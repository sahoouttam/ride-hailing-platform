CREATE TABLE ledger_entries (
    id               UUID          PRIMARY KEY,
    transaction_id   UUID          NOT NULL REFERENCES ledger_transactions (id),
    account          VARCHAR(32)   NOT NULL,
    entry_type       VARCHAR(8)    NOT NULL,
    amount_minor     BIGINT        NOT NULL,
    currency         CHAR(3)       NOT NULL,
    CONSTRAINT chk_ledger_entry_type CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_ledger_entry_amount CHECK (amount_minor > 0)
);

CREATE INDEX idx_ledger_entry_transaction_id ON ledger_entry (transaction_id);