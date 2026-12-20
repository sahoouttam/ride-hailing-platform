package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripPaymentAuthorized implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final UUID authorizationId;

    public TripPaymentAuthorized(TripId tripId, Instant occurredAt, UUID authorizationId) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.authorizationId = Objects.requireNonNull(authorizationId, "authorizationId must not be null");
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getAuthorizationId() {
        return authorizationId;
    }

    
}
