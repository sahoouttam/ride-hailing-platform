package com.ride.hailing.platform.pricing.application.fake;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.ride.hailing.platform.pricing.application.port.outbound.ProcessedMessagePort;

public class FakeProcessedMessagePort implements ProcessedMessagePort  {

    private final Set<UUID> processed = ConcurrentHashMap.newKeySet();

    @Override
    public boolean markProcessed(UUID messageId) {
        return processed.add(messageId);
    }
    
}
