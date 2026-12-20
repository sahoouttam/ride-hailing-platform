package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.Objects;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripFareEstimated implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final Money fare;

    public TripFareEstimated(TripId tripId, Instant occurredAt, Money fare) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        this.fare = Objects.requireNonNull(fare, "fare must not be null");
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Money getFare() {
        return fare;
    }
}
