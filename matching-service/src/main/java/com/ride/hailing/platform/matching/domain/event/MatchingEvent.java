package com.ride.hailing.platform.matching.domain.event;

import java.time.Instant;
import java.util.UUID;

public interface MatchingEvent {
    
    UUID getTripId();

    Instant getOccurredAt();
}
