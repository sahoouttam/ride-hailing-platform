package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.application.port.outbound.PendingMatchPort;
import com.ride.hailing.platform.matching.domain.model.PendingMatch;

public class StreamsPendingMatchAdapter implements PendingMatchPort {

    private final KeyValueStore<String, PendingMatch> keyValueStore;

    public StreamsPendingMatchAdapter(KeyValueStore<String, PendingMatch> keyValueStore) {
        this.keyValueStore = keyValueStore;
    }

    @Override
    public void save(PendingMatch pendingMatch) {
        keyValueStore.put(pendingMatch.tripId().toString(), pendingMatch);
    }

    @Override
    public Optional<PendingMatch> findByTripId(UUID tripId) {
        return Optional.ofNullable(keyValueStore.get(tripId.toString()));
    }

    @Override
    public List<PendingMatch> findAll() {
        List<PendingMatch> pendingMatchs = new ArrayList<>();
        try (KeyValueIterator<String, PendingMatch> iterator = keyValueStore.all()) {
            while (iterator.hasNext()) {
                pendingMatchs.add(iterator.next().value);
            }
        }
        return pendingMatchs;
    }

    @Override
    public void delete(UUID tripId) {
        keyValueStore.delete(tripId.toString());
    }
    
}
