package com.ride.hailing.platform.matching.application.fake;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.ride.hailing.platform.matching.application.port.outbound.MatchResultPublisherPort;
import com.ride.hailing.platform.matching.domain.event.MatchingEvent;

public class FakeMatchResultPublisherPort implements MatchResultPublisherPort {

    private final List<MatchingEvent> published = new ArrayList<>();

    @Override
    public void publish(MatchingEvent event) {
        published.add(event);
    }

    public List<MatchingEvent> all() {
        return List.copyOf(published);
    }

    public <T extends MatchingEvent> List<T> eventsOfType(Class<T> type) {
        return published.stream()
                .filter(type::isInstance)
                .map(type::cast)
                .collect(Collectors.toList());
    }
    
}
