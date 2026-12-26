package com.ride.hailing.platform.payment.application.port.outbound;

import java.util.UUID;

public interface ProcessedMessagePort {
    
    boolean markProcessed(UUID messageId);
}