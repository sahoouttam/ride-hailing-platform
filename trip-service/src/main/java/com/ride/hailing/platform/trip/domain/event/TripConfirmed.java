package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripConfirmed implements TripEvent {

    private final TripId tripId;
    private final Instant occurredAt;
    private final UUID riderId;
    private final UUID driverId;

    public TripConfirmed(TripId tripId, Instant occurredAt, UUID riderId, UUID driverId) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.riderId = Objects.requireNonNull(riderId, "riderId must not be null");
        this.driverId = Objects.requireNonNull(driverId, "driverId must not be null");
    }

    @Override
    public TripId getTripId() {
        return tripId;
    }

    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getRiderId() {
        return riderId;
    }

    public UUID getDriverId() {
        return driverId;
    }
    
    
}
