package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;

public class TripRequested implements TripEvent {
    
    private final TripId tripId;
    private final Instant occurredAt;
    private final UUID riderId;
    private final UUID paymentMethodId;
    private final List<Waypoint> waypoints;

    public TripRequested(TripId tripId, Instant occuredAt, UUID riderId, 
                            UUID paymentMethodId, List<Waypoint> waypoints) {
        this.tripId = Objects.requireNonNull(tripId, "tripId must not be null");
        this.occurredAt = Objects.requireNonNull(occuredAt, "occurredAt must not be null");
        this.riderId = Objects.requireNonNull(riderId, "riderId must not be null");
        this.paymentMethodId = Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        this.waypoints = List.copyOf(Objects.requireNonNull(waypoints, "waypoints must not be null"));
    }

    public TripId getTripId() {
        return tripId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getRiderId() {
        return riderId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public List<Waypoint> getWaypoints() {
        return waypoints;
    }

}
