CREATE TABLE trip_fares (
    fare_id                 UUID         PRIMARY KEY,
    trip_id                 UUID         NOT NULL UNIQUE,
    fare_status             VARCHAR(16)  NOT NULL,
    estimated_amount_minor  BIGINT       NOT NULL,
    estimated_currency      CHAR(3)      NOT NULL,
    final_amount_minor      BIGINT,
    final_currency          CHAR(3),
    version                 BIGINT       NOT NULL,
    created_at              TIMESTAMPTZ  NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_trip_fares_status
        CHECK (fare_status IN ('ESTIMATED', 'FINALIZED')),
    CONSTRAINT chk_trip_fares_amounts
        CHECK (estimated_amount_minor >= 0 AND (final_amount_minor IS NULL OR final_amount_minor >= 0)),
    CONSTRAINT chk_trip_fares_final_fields
        CHECK (
            (fare_status = 'ESTIMATED' AND final_amount_minor IS NULL AND final_currency IS NULL)
            OR
            (fare_status = 'FINALIZED' AND final_amount_minor IS NOT NULL AND final_currency IS NOT NULL)
        )
);