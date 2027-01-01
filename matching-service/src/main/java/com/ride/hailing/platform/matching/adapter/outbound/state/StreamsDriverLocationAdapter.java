package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.ArrayList;
import java.util.List;

import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.application.port.outbound.DriverLocationPort;
import com.ride.hailing.platform.matching.domain.model.DriverLocation;

public class StreamsDriverLocationAdapter implements DriverLocationPort {

    private final KeyValueStore<String, DriverLocation> keyValueStore;

    public StreamsDriverLocationAdapter(KeyValueStore<String, DriverLocation> keyValueStore) {
        this.keyValueStore = keyValueStore;
    }

    @Override
    public void save(DriverLocation location) {
        keyValueStore.put(location.driverId().toString(), location);
    }

    @Override
    public List<DriverLocation> findAll() {
        List<DriverLocation> locations = new ArrayList<>();
        try (KeyValueIterator<String, DriverLocation> iterator = keyValueStore.all()) {
            while (iterator.hasNext()) {
                locations.add(iterator.next().value);
            }
        }
        return locations;
    }
    
}
