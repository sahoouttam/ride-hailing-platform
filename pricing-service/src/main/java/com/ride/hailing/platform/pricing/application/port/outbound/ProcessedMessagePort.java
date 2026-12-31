package com.ride.hailing.platform.pricing.application.port.outbound;

import java.util.UUID;

public interface ProcessedMessagePort {
    
    boolean markProcessed(UUID messageId);
}
