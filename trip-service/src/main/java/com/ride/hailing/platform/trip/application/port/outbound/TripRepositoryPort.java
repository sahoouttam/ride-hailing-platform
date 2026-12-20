package com.ride.hailing.platform.trip.application.port.outbound;

import java.util.Optional;

import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;

public interface TripRepositoryPort {
    
    Trip save(Trip trip);

    Optional<Trip> findById(TripId tripId);
}
