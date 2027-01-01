package com.ride.hailing.platform.matching.application.fake;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ride.hailing.platform.matching.application.port.outbound.DriverLocationPort;
import com.ride.hailing.platform.matching.domain.model.DriverLocation;

public class FakeDriverLocationPort implements DriverLocationPort {

    private final Map<UUID, DriverLocation> store = new HashMap<>();

    @Override
    public void save(DriverLocation location) {
        store.put(location.driverId(), location);
    }

    @Override
    public List<DriverLocation> findAll() {
        return List.copyOf(store.values());
    }
    
}
