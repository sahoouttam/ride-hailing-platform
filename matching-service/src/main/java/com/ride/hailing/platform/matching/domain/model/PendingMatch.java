package com.ride.hailing.platform.matching.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PendingMatch(UUID tripId, GeoPoint pickup, Instant requestedAt) {

    public PendingMatch {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(pickup, "pickup must not be null");
        Objects.requireNonNull(requestedAt, "requestedAt must not be null");
    }

    public boolean hasTimedOut(Instant now, Duration timeout) {
        return !requestedAt.plus(timeout).isAfter(now);
    }
}