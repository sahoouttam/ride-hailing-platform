package com.ride.hailing.platform.matching.domain.event;

import java.time.Instant;
import java.util.UUID;

public class DriverReserved implements MatchingEvent {
    
    private final UUID tripId;
    private final UUID driverId;
    private final Instant occurredAt;

    public DriverReserved(UUID tripId, UUID driverId, Instant occurredAt) {
        this.tripId = tripId;
        this.driverId = driverId;
        this.occurredAt = occurredAt;
    }

    @Override
    public UUID getTripId() {
        return tripId;
    }

    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getDriverId() {
        return driverId;
    }
}
