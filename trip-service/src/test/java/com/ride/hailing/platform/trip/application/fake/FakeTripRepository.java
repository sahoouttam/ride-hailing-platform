package com.ride.hailing.platform.trip.application.fake;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import com.ride.hailing.platform.trip.application.port.outbound.TripRepositoryPort;
import com.ride.hailing.platform.trip.domain.model.Trip;
import com.ride.hailing.platform.trip.domain.model.TripId;

public class FakeTripRepository implements TripRepositoryPort {

    private final Map<TripId, Trip> store = new HashMap<>();
    private int saveCount;

    @Override
    public Trip save(Trip trip) {
        saveCount++;
        store.put(trip.getTripId(), trip);
        return trip;
    }

    @Override
    public Optional<Trip> findById(TripId tripId) {
        return Optional.ofNullable(store.get(tripId));
    }
    
    public boolean contains(TripId tripId) {
        return store.containsKey(tripId);
    }

    public int saveCount() { 
        return saveCount; 
    }
}
