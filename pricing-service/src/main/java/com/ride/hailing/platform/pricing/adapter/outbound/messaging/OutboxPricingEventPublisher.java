package com.ride.hailing.platform.pricing.adapter.outbound.messaging;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.pricing.application.port.outbound.PricingEventPublisherPort;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.pricing.infrastructure.outbox.OutboxEventService;

@Component
public class OutboxPricingEventPublisher implements PricingEventPublisherPort {

    private final OutboxEventService outboxEventService;
    private final PricingEventAvroMapper pricingEventAvroMapper;

    public OutboxPricingEventPublisher(OutboxEventService outboxEventService,
            PricingEventAvroMapper pricingEventAvroMapper) {
        this.outboxEventService = outboxEventService;
        this.pricingEventAvroMapper = pricingEventAvroMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(List<PricingEvent> events) {
        Objects.requireNonNull(events, "events must not be null");

        for (PricingEvent event : events) {
            String messageKey = event.getTripId().toString();
            UUID eventId = UUID.randomUUID();
            GenericRecord record = pricingEventAvroMapper.toRecord(eventId, event);
            outboxEventService.save(eventId, KafkaTopics.TOPIC_FARE_EVENTS, messageKey, record);
        }
    }
    
}
