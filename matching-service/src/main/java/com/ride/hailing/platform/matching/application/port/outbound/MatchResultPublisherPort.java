package com.ride.hailing.platform.matching.application.port.outbound;

import com.ride.hailing.platform.matching.domain.event.MatchingEvent;

public interface MatchResultPublisherPort {
    
    void publish(MatchingEvent event);
}
