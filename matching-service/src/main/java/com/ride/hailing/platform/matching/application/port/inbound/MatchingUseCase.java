package com.ride.hailing.platform.matching.application.port.inbound;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.matching.domain.model.GeoPoint;

public interface MatchingUseCase {
    
    void updateDriverLocation(UUID driverId, GeoPoint position, Instant observedAt);

    void requestMatch(UUID commandId, UUID tripId, GeoPoint pickup);

    void releaseReservation(UUID commandId, UUID tripId, UUID driverId);

    void completeTrip(UUID messageId, UUID tripId, UUID driverId);

    void retryPendingMatches();
}
