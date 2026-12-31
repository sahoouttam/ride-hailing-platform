package com.ride.hailing.platform.pricing.application.fake;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.ride.hailing.platform.pricing.application.port.outbound.TripFareRepositoryPort;
import com.ride.hailing.platform.pricing.domain.model.FareId;
import com.ride.hailing.platform.pricing.domain.model.TripFare;

public class FakeTripFareRepository implements TripFareRepositoryPort {

    private final Map<FareId, TripFare> byId = new ConcurrentHashMap<>();
    private final Map<UUID, TripFare> byTripId = new ConcurrentHashMap<>();
    private final AtomicInteger saves = new AtomicInteger();

    @Override
    public void save(TripFare tripFare) {
        byId.put(tripFare.getFareId(), tripFare);
        byTripId.put(tripFare.getTripId(), tripFare);
        saves.incrementAndGet();
    }

    @Override
    public Optional<TripFare> findByTripId(UUID tripId) {
        return Optional.ofNullable(byTripId.get(tripId));
    }

    @Override
    public Optional<TripFare> findById(FareId fareId) {
        return Optional.ofNullable(byId.get(fareId));
    }
    
    public int saveCount() {
        return saves.get();
    }
}
