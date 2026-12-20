package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripCompleted implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final Money finalFare;
    private final UUID authorizationId;

    public TripCompleted(TripId tripId, Instant occurredAt, Money finalFare, UUID authorizationId) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.finalFare = Objects.requireNonNull(finalFare, "finalFare must not be null");
        this.authorizationId = Objects.requireNonNull(authorizationId, "authorizationId must not be null");
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Money getFinalFare() {
        return finalFare;
    }

    public UUID getAuthorizationId() {
        return authorizationId;
    }

}
