package com.ride.hailing.platform.pricing.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.Money;

public final class FinalFareCalculated implements PricingEvent {

    private final UUID tripId;
    private final Money finalFare;
    private final Instant occurredAt;

    public FinalFareCalculated(UUID tripId, Money finalFare, Instant occurredAt) {
        this.tripId = tripId;
        this.finalFare = finalFare;
        this.occurredAt = occurredAt;
    }

    @Override
    public UUID getTripId() {
        return tripId;
    }

    public Money getFinalFare() {
        return finalFare;
    }

    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }
}