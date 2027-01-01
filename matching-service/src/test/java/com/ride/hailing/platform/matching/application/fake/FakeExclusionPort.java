package com.ride.hailing.platform.matching.application.fake;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.ride.hailing.platform.matching.application.port.outbound.ExclusionPort;

public class FakeExclusionPort implements ExclusionPort {

    private final Map<UUID, Set<UUID>> store = new HashMap<>();

    @Override
    public Set<UUID> excludedDrivers(UUID tripId) {
        return Set.copyOf(store.getOrDefault(tripId, Set.of()));
    }

    @Override
    public void exclude(UUID tripId, UUID driverId) {
        store.computeIfAbsent(tripId, id -> new HashSet<>()).add(driverId);
    }

    @Override
    public void clear(UUID tripId) {
        store.remove(tripId);
    } 
}
