package com.ride.hailing.platform.trip.application.port.inbound;

import com.ride.hailing.platform.trip.domain.model.TripId;

public interface TripCommandUseCase {
    
    TripId requestTrip(RequestTripCommand requestTripCommand);

    void cancelTrip(TripId tripId, String reason);
}
