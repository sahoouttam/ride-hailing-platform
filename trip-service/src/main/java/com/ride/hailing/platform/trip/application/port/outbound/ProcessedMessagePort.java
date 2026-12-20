package com.ride.hailing.platform.trip.application.port.outbound;

import java.util.UUID;

public interface ProcessedMessagePort {
    
    boolean markProcessed(UUID messageId);
}
