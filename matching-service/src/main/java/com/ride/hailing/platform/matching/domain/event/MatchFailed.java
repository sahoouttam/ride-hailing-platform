package com.ride.hailing.platform.matching.domain.event;

import java.time.Instant;
import java.util.UUID;

public class MatchFailed implements MatchingEvent {
    
    private final UUID tripId;
    private final String reason;
    private final Instant occurredAt;

    public MatchFailed(UUID tripId, String reason, Instant occurredAt) {
        this.tripId = tripId;
        this.reason = reason;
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

    public String getReason() {
        return reason;
    }    
}
