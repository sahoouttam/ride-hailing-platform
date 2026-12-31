package com.ride.hailing.platform.pricing.application.port.outbound;

import java.util.List;

import com.ride.hailing.platform.pricing.domain.event.PricingEvent;

public interface PricingEventPublisherPort {
    
    void publish(List<PricingEvent> events);
}
