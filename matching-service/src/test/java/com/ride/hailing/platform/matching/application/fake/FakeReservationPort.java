package com.ride.hailing.platform.matching.application.fake;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.matching.application.port.outbound.ReservationPort;
import com.ride.hailing.platform.matching.domain.model.Reservation;

public class FakeReservationPort implements ReservationPort {

    private final Map<UUID, Reservation> byTrip = new HashMap<>();
    private final Map<UUID, Reservation> byDriver = new HashMap<>();

    @Override
    public void save(Reservation reservation) {
        byTrip.put(reservation.tripId(), reservation);
        byDriver.put(reservation.driverId(), reservation);
    }

    @Override
    public Optional<Reservation> findByTripId(UUID tripId) {
        return Optional.ofNullable(byTrip.get(tripId));
    }

    @Override
    public Optional<Reservation> findByDriverId(UUID driverId) {
        return Optional.ofNullable(byDriver.get(driverId));
    }

    @Override
    public void delete(Reservation reservation) {
        byTrip.remove(reservation.tripId());
        byDriver.remove(reservation.driverId());
    }
    
}
