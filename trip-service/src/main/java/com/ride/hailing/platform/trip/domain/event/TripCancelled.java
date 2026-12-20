package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripCancelled implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final String reason;
    private final UUID authorizationId;
    private final UUID driverId;

    public TripCancelled(TripId tripId, Instant occurredAt, String reason, UUID authorizationId, UUID driverId) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
        this.reason = reason;
        this.authorizationId = authorizationId;
        this.driverId = driverId;
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getReason() {
        return reason;
    }

    public UUID getAuthorizationId() {
        return authorizationId;
    }

    public UUID getDriverId() {
        return driverId;
    }

    
}
