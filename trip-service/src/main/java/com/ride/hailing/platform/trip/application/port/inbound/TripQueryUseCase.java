package com.ride.hailing.platform.trip.application.port.inbound;

import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;

public interface TripQueryUseCase {
    
    Trip getTrip(TripId tripId);
}
