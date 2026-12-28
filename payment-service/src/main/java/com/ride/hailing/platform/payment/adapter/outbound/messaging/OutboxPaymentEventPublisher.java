package com.ride.hailing.platform.payment.adapter.outbound.messaging;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.payment.application.port.outbound.PaymentEventPublisherPort;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;
import com.ride.hailing.platform.payment.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.payment.infrastructure.outbox.OutboxEventService;

@Component
public class OutboxPaymentEventPublisher implements PaymentEventPublisherPort {
    
    private final OutboxEventService outboxEventService;
    private final PaymentEventAvroMapper paymentEventAvroMapper;

    public OutboxPaymentEventPublisher(OutboxEventService outboxEventService, 
                                    PaymentEventAvroMapper paymentEventAvroMapper) {
        this.outboxEventService = outboxEventService;
        this.paymentEventAvroMapper = paymentEventAvroMapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(List<PaymentEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        
        for (PaymentEvent event : events) {
            UUID eventId = UUID.randomUUID();
            Optional<GenericRecord> record = paymentEventAvroMapper.toRecord(eventId, event);
            if (record.isEmpty()) {
                String messageKey = event.getTripId().toString();
                outboxEventService.save(eventId, KafkaTopics.TOPIC_PAYMENT_EVENTS, messageKey, record.get());
            }
        }
    }
}
