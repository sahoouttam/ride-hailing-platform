package com.ride.hailing.platform.payment.infrastructure.outbox;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "outbox_event")
public class OutboxEvent {
    
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "topic", nullable = false, length = 128)
    private String topic;

    @Column(name = "message_key", nullable = false, length = 128)
    private String messageKey;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "failed_at")
    private Instant failedAt;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "sequence_no", insertable = false, updatable = false)
    private Long sequenceNo;

    private static final int MAX_FAILURE_REASON_LENGTH = 1000;

    protected OutboxEvent() {
    }

    public OutboxEvent(UUID id, String topic, String messageKey, String eventType, String payload, Instant createdAt) {
        this.id = id;
        this.topic = topic;
        this.messageKey = messageKey;
        this.eventType = eventType;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public void markPublished(Instant publishedAt) {
        this.publishedAt = publishedAt;
    }

    public void markFailed(Instant failedAt, String reason) {
        this.failedAt = Objects.requireNonNull(failedAt, "failedAt must not be null");
        this.failureReason = truncateFailureReason(reason);
    }

    private static String truncateFailureReason(String reason) {
        if (reason == null) return null;
        return reason.length() <= MAX_FAILURE_REASON_LENGTH ? reason
            : reason.substring(0, MAX_FAILURE_REASON_LENGTH);
    }

    public UUID getId() {
        return id;
    }

    public String getTopic() {
        return topic;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public String getEventType() {
        return eventType;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getFailedAt() {
        return failedAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Long getSequenceNo() {
        return sequenceNo;
    }
}
