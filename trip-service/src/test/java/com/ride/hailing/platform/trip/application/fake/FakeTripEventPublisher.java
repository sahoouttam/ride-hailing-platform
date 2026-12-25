package com.ride.hailing.platform.trip.application.fake;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.ride.hailing.platform.trip.application.port.outbound.TripEventPublisherPort;
import com.ride.hailing.platform.trip.domain.event.TripEvent;

public class FakeTripEventPublisher implements TripEventPublisherPort {

    private final List<TripEvent> publishedEvents = new ArrayList<>();

    @Override
    public void publish(List<TripEvent> events) {
        publishedEvents.addAll(events);
    }

    public <T extends TripEvent> List<T> eventsOfType(Class<T> type) {
        return publishedEvents.stream()
                    .filter(type::isInstance)
                    .map(type::cast)
                    .collect(Collectors.toList());
    }

    public List<TripEvent> all() { 
        return List.copyOf(publishedEvents); 
    }

    public void clear() {
        publishedEvents.clear();
    }
    
}
