package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripDriverReleased implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final UUID driverId;

    public TripDriverReleased(TripId tripId, Instant occurredAt, UUID driverId) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.driverId = Objects.requireNonNull(driverId, "driverId must not be null");
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getDriverId() {
        return driverId;
    }

    
}
