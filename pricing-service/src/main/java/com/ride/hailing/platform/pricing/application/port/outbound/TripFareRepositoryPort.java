package com.ride.hailing.platform.pricing.application.port.outbound;

import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.pricing.domain.model.FareId;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

public interface TripFareRepositoryPort {
    
    void save(TripFare tripFare);

    Optional<TripFare> findById(FareId fareId);

    Optional<TripFare> findByTripId(UUID tripId);
}
