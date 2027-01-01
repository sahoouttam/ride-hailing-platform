package com.ride.hailing.platform.matching.application.fake;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.matching.application.port.outbound.PendingMatchPort;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;

public class FakePendingMatchPort implements PendingMatchPort {

    private final Map<UUID, PendingMatch> store = new LinkedHashMap<>();

    @Override
    public void save(PendingMatch pendingMatch) {
        store.put(pendingMatch.tripId(), pendingMatch);
    }

    @Override
    public Optional<PendingMatch> findByTripId(UUID tripId) {
        return Optional.ofNullable(store.get(tripId));
    }

    @Override
    public List<PendingMatch> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public void delete(UUID tripId) {
        store.remove(tripId);
    }
    
}
