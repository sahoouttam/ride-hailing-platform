package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.trip.application.port.outbound.TripEventPublisherPort;
import com.ride.hailing.platform.trip.domain.event.TripEvent;
import com.ride.hailing.platform.trip.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.trip.infrastructure.outbox.OutboxEventService;

@Component
public class OutboxTripEventPublisher implements TripEventPublisherPort {
    
    private final OutboxEventService outboxEventService;
    private final TripEventAvroMapper tripEventAvroMapper;

    public OutboxTripEventPublisher(OutboxEventService outboxEventService, 
                                    TripEventAvroMapper tripEventAvroMapper) {
        this.outboxEventService = outboxEventService;
        this.tripEventAvroMapper = tripEventAvroMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(List<TripEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        
        for (TripEvent event : events) {
            String messageKey = event.getTripId().value().toString();
            UUID eventId = UUID.randomUUID();
            GenericRecord record = tripEventAvroMapper.toRecord(eventId, event);
            outboxEventService.save(eventId, KafkaTopics.TOPIC_TRIP_EVENTS, messageKey, record);
        }
    }
}
