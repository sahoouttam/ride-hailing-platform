package com.ride.hailing.platform.trip.application.port.outbound;

import java.util.List;

import com.ride.hailing.platform.trip.domain.event.TripEvent;

public interface TripEventPublisherPort {
    
    void publish(List<TripEvent> events);
}
