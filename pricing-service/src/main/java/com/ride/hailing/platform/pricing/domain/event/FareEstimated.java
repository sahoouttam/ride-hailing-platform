package com.ride.hailing.platform.pricing.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.Money;

public final class FareEstimated implements PricingEvent {

    private final UUID tripId;
    private final Money estimatedFare;
    private final Instant occurredAt;

    public FareEstimated(UUID tripId, Money estimatedFare, Instant occurredAt) {
        this.tripId = tripId;
        this.estimatedFare = estimatedFare;
        this.occurredAt = occurredAt;
    }

    @Override
    public UUID getTripId() {
        return tripId;
    }

    public Money getEstimatedFare() {
        return estimatedFare;
    }

    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }
}