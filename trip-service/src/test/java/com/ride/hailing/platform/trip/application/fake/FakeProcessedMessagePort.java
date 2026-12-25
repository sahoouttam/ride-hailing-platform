package com.ride.hailing.platform.trip.application.fake;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.ride.hailing.platform.trip.application.port.outbound.ProcessedMessagePort;

public class FakeProcessedMessagePort implements ProcessedMessagePort {

    private final Set<UUID> seen = new HashSet<>();

    @Override
    public boolean markProcessed(UUID messageId) {
        return seen.add(messageId);
    }
    
    public boolean wasProcessed(UUID messageId) {
        return seen.contains(messageId);
    }

    public int processedCount() {
        return seen.size();
    }
}
