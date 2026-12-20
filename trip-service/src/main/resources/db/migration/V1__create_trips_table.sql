CREATE TABLE trips (
    id                           UUID           PRIMARY KEY,
    rider_id                     UUID           NOT NULL,
    payment_method_id            UUID           NOT NULL,
    driver_id                    UUID,
    payment_authorization_id     UUID,
    estimated_fare_amount        NUMERIC(19, 2),
    estimated_fare_currency      VARCHAR(3),
    final_fare_amount            NUMERIC(19, 2),
    final_fare_currency          VARCHAR(3),
    trip_status                  VARCHAR(32)    NOT NULL,
    version                      BIGINT         NOT NULL DEFAULT 0,
    requested_at                 TIMESTAMPTZ    NOT NULL,
    created_at                   TIMESTAMPTZ    NOT NULL,
    updated_at                   TIMESTAMPTZ    NOT NULL
);

CREATE INDEX idx_trips_rider_id
    ON trips (rider_id);