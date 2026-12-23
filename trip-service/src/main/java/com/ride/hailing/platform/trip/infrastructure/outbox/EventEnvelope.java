package com.ride.hailing.platform.trip.infrastructure.outbox;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class EventEnvelope<T> {
    
    private final UUID eventId;
    private final String eventType;
    private final String aggregateId;
    private final Instant occurredAt;
    private final T payload;

    public EventEnvelope(UUID eventId, String eventType, String aggregateId, Instant occurredAt, T payload) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.aggregateId = aggregateId;
        this.occurredAt = occurredAt;
        this.payload = payload;
    }

    public static <T> EventEnvelope<T> of(String eventType, String aggregateId, T payload) {
        return new EventEnvelope<>(UUID.randomUUID(), eventType, aggregateId, Instant.now(), payload);
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public T getPayload() {
        return payload;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EventEnvelope<?> that)) {
            return false;
        }
        return Objects.equals(eventId, that.eventId)
                && Objects.equals(eventType, that.eventType)
                && Objects.equals(aggregateId, that.aggregateId)
                && Objects.equals(occurredAt, that.occurredAt)
                && Objects.equals(payload, that.payload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, eventType, aggregateId, occurredAt, payload);
    }

    @Override
    public String toString() {
        return "EventEnvelope["
                + "eventId=" + eventId
                + ", eventType=" + eventType
                + ", aggregateId=" + aggregateId
                + ", occurredAt=" + occurredAt
                + ", payload=" + payload
                + ']';
    }
}
