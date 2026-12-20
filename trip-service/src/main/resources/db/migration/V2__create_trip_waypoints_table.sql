CREATE TABLE trip_waypoints (
    trip_id                      UUID             NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    sequence                     INTEGER          NOT NULL,
    waypoint_type                VARCHAR(24)      NOT NULL,
    latitude                     DOUBLE PRECISION NOT NULL,
    longitude                    DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (trip_id, sequence)
);