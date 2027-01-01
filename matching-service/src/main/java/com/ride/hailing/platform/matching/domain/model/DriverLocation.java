package com.ride.hailing.platform.matching.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record DriverLocation(UUID driverId, GeoPoint position, Instant lastSeen) {

    public DriverLocation {
        Objects.requireNonNull(driverId, "driverId must not be null");
        Objects.requireNonNull(position, "position must not be null");
        Objects.requireNonNull(lastSeen, "lastSeen must not be null");
    }

    public boolean isFresh(Instant now, Duration maxAge) {
        return !lastSeen.plus(maxAge).isBefore(now);
    }
}