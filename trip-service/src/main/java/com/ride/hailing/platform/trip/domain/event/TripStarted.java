package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripStarted implements TripEvent {

    private final TripId tripId;
    private final Instant occurredAt;

    public TripStarted(TripId tripId, Instant occurredAt) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
    }

    @Override
    public TripId getTripId() {
        return tripId;
    }

    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }
    
}
