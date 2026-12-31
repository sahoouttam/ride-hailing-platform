package com.ride.hailing.platform.pricing.domain.event;

import java.time.Instant;
import java.util.UUID;

public interface PricingEvent {

    UUID getTripId();

    Instant getOccurredAt();
}