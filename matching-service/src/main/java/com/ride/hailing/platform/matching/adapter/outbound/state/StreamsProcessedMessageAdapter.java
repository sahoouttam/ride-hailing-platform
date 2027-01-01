package com.ride.hailing.platform.matching.adapter.outbound.state;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.state.KeyValueIterator;
import org.apache.kafka.streams.state.KeyValueStore;

import com.ride.hailing.platform.matching.application.port.outbound.ProcessedMessagePort;

public class StreamsProcessedMessageAdapter implements ProcessedMessagePort {

    private final KeyValueStore<String, Long> keyValueStore;
    private final Clock clock;


    public StreamsProcessedMessageAdapter(KeyValueStore<String, Long> keyValueStore, Clock clock) {
        this.keyValueStore = keyValueStore;
        this.clock = clock;
    }

    @Override
    public boolean markProcessed(UUID messageId) {
        return keyValueStore.putIfAbsent(messageId.toString(), clock.millis()) == null;
    }
    
    public int purgeOlderThan(Instant cutoff) {
        List<String> expired = new ArrayList<>();
        try (KeyValueIterator<String, Long> iterator = keyValueStore.all()) {
            while (iterator.hasNext()) {
                KeyValue<String, Long> entry = iterator.next();
                if (entry.value < cutoff.toEpochMilli()) {
                    expired.add(entry.key);
                }
            }
        }
        expired.forEach(keyValueStore::delete);
        return expired.size();
    }
}
