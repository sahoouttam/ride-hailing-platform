package com.ride.hailing.platform.pricing.infrastructure.outbox;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.extern.slf4j.Slf4j;
import org.apache.avro.generic.GenericRecord;

@Slf4j
@Service
public class OutboxPublisherService {

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, GenericRecord> kafkaTemplate;
    private final int batchSize;
    private final AvroSchemaCatalog avroSchemaCatalog;

    public OutboxPublisherService(OutboxEventRepository outboxEventRepository,
                                    KafkaTemplate<String, GenericRecord> kafkaTemplate,
                                    @Value("${outbox.batch-size:100}") int batchSize,
                                    AvroSchemaCatalog avroSchemaCatalog) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.batchSize = batchSize;
        this.avroSchemaCatalog = avroSchemaCatalog;
    }

    @Transactional
    public int publishPending() {
        List<OutboxEvent> pendingEvents = outboxEventRepository
                .findByPublishedAtIsNullAndFailedAtIsNullOrderBySequenceNoAsc(
                            PageRequest.of(0, batchSize));
        if (pendingEvents.isEmpty()) return 0;

        int publishedCount = 0;
        for (OutboxEvent outboxEvent : pendingEvents) {
            try {
                GenericRecord record = avroSchemaCatalog.fromAvroJson(
                    outboxEvent.getEventType(), outboxEvent.getPayload());
                try {
                    kafkaTemplate.send(outboxEvent.getTopic(), outboxEvent.getMessageKey(), record)
                                        .get(10, TimeUnit.SECONDS);
                    outboxEvent.markPublished(Instant.now());
                    publishedCount += 1;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("Interrupted while publishing outbox event {}", outboxEvent.getId(), e);
                    break;
                } catch (Exception e) {
                    log.warn("Failed to publish outbox event {}", outboxEvent.getId(), e);
                    break;
                }
            } catch (IllegalArgumentException | AvroPayloadException ex) {
                outboxEvent.markFailed(Instant.now(), ex.getMessage());
                log.error("Poison-pill outbox event {} ({}) marked failed",
                            outboxEvent.getId(), outboxEvent.getEventType(), ex);
            }
        }
        return publishedCount;
    }
}
