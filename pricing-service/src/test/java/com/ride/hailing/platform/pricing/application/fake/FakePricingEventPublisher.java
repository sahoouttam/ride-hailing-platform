package com.ride.hailing.platform.pricing.application.fake;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.ride.hailing.platform.pricing.application.port.outbound.PricingEventPublisherPort;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;

public class FakePricingEventPublisher implements PricingEventPublisherPort {

    private List<PricingEvent> published = new ArrayList<>();

    @Override
    public void publish(List<PricingEvent> events) {
        published.addAll(events);
    }

    public List<PricingEvent> all() {
        return List.copyOf(published);
    }
    
    public <T extends PricingEvent> List<T> eventsOfType(Class<T> type) {
        return published.stream()
            .filter(type::isInstance)
            .map(type::cast)
            .collect(Collectors.toList());
    }

}
