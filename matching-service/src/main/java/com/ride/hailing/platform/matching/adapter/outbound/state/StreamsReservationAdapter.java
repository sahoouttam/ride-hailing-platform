package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.Optional;
import java.util.UUID;

import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.application.port.outbound.ReservationPort;
import com.ride.hailing.platform.matching.domain.model.Reservation;

public class StreamsReservationAdapter implements ReservationPort {

    private final KeyValueStore<String, Reservation> byTrip;
    private final KeyValueStore<String, Reservation> byDriver;

    public StreamsReservationAdapter(KeyValueStore<String, Reservation> byTrip,
                            KeyValueStore<String, Reservation> byDriver) {
        this.byTrip = byTrip;
        this.byDriver = byDriver;
    }

    @Override
    public void save(Reservation reservation) {
        byTrip.put(reservation.tripId().toString(), reservation);
        byDriver.put(reservation.driverId().toString(), reservation);
    }

    @Override
    public Optional<Reservation> findByTripId(UUID tripId) {
        return Optional.ofNullable(byTrip.get(tripId.toString()));
    }

    @Override
    public Optional<Reservation> findByDriverId(UUID driverId) {
        return Optional.ofNullable(byDriver.get(driverId.toString()));
    }

    @Override
    public void delete(Reservation reservation) {
        byTrip.delete(reservation.tripId().toString());
        byDriver.delete(reservation.driverId().toString());
    }
    
}
