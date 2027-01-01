package com.ride.hailing.platform.matching.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Reservation(UUID tripId, UUID driverId, Instant reservedAt) {

    public Reservation {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(driverId, "driverId must not be null");
        Objects.requireNonNull(reservedAt, "reservedAt must not be null");
    }
}