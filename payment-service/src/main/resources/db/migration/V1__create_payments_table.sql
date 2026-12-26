CREATE TABLE payments (
    id                         UUID           PRIMARY KEY,
    trip_id                    UUID           NOT NULL,
    payment_method_id          UUID           NOT NULL,
    payment_status                     VARCHAR(16)    NOT NULL,
    authorized_amount_minor    BIGINT         NOT NULL,
    authorized_currency        CHAR(3)        NOT NULL,
    captured_amount_minor      BIGINT,
    captured_currency          CHAR(3),
    failure_reason             VARCHAR(255),
    version                    BIGINT         NOT NULL,
    created_at                 TIMESTAMPTZ    NOT NULL,
    updated_at                 TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_payments_trip_id UNIQUE (trip_id),
    CONSTRAINT chk_payments_status CHECK (payment_status IN ('AUTHORIZED', 'CAPTURED', 'VOIDED', 'FAILED')),
    CONSTRAINT chk_payments_authorized_amount CHECK (authorized_amount_minor > 0),
    CONSTRAINT chk_payments_captured_amount CHECK (captured_amount_minor IS NULL OR captured_amount_minor > 0)
);