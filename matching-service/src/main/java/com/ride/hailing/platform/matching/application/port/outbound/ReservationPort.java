package com.ride.hailing.platform.matching.application.port.outbound;

import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.matching.domain.model.Reservation;

public interface ReservationPort {
    
    void save(Reservation reservation);


    Optional<Reservation> findByTripId(UUID tripId);

    Optional<Reservation> findByDriverId(UUID driverId);

    void delete(Reservation reservation);
}
