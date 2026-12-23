package com.ride.hailing.platform.trip.infrastructure.outbox;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class OutboxEventService {
    
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxEventService(OutboxEventRepository outboxEventRepository, ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void save(String topic, String key, String eventType, Object payload) {
        EventEnvelope<Object> eventEnvelope = EventEnvelope.of(eventType, key, payload);
        String json = serialize(eventEnvelope);
        OutboxEvent outboxEvent = new OutboxEvent(eventEnvelope.getEventId(), topic, key, 
                            eventType, json, eventEnvelope.getOccurredAt());
        outboxEventRepository.save(outboxEvent);
    }

    private String serialize(EventEnvelope<Object> envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize outbox event " + envelope.getEventId(), e);
        }
    }
}
