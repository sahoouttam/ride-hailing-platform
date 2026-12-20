package com.ride.hailing.platform.trip.domain.event;

import java.time.Instant;

import com.ride.hailing.platform.trip.domain.model.TripId;

public interface TripEvent {
    
    TripId getTripId();
    Instant getOccurredAt();
}
