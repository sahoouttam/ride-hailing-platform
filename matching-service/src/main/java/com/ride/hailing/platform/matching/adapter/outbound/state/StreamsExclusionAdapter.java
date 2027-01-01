package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.application.port.outbound.ExclusionPort;

public class StreamsExclusionAdapter implements ExclusionPort {

    private final KeyValueStore<String, ExcludedDrivers> keyValueStore;

    public StreamsExclusionAdapter(KeyValueStore<String, ExcludedDrivers> keyValueStore) {
        this.keyValueStore = keyValueStore;
    }

    @Override
    public Set<UUID> excludedDrivers(UUID tripId) {
        ExcludedDrivers excluded = keyValueStore.get(tripId.toString());
        return excluded == null ? Set.of() : new HashSet<>(excluded.driverIds());
    }

    @Override
    public void exclude(UUID tripId, UUID driverId) {
        ExcludedDrivers current = keyValueStore.get(tripId.toString());
        List<UUID> updated = current == null ? new ArrayList<>() : 
                                new ArrayList<>(current.driverIds());
        if (!updated.contains(driverId)) {
            updated.add(driverId);
        }
        keyValueStore.put(tripId.toString(), new ExcludedDrivers(updated));
    }

    @Override
    public void clear(UUID tripId) {
        keyValueStore.delete(tripId.toString());
    }
}
