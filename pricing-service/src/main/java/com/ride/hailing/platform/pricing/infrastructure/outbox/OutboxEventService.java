package com.ride.hailing.platform.pricing.infrastructure.outbox;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxEventService {
    
    private final OutboxEventRepository outboxEventRepository;
    private final AvroSchemaCatalog avroSchemaCatalog;
    private final Clock clock;

    public OutboxEventService(OutboxEventRepository outboxEventRepository, 
                            AvroSchemaCatalog avroSchemaCatalog,
                            Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.avroSchemaCatalog = avroSchemaCatalog;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent save(UUID id, String topic, String key, GenericRecord genericRecord) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(genericRecord, "record must not be null");

        String correlationId = extractCorrelationId(genericRecord);
        if (!id.toString().equals(correlationId)) {
            throw new IllegalArgumentException("Outbox id " + id + 
                    " does not match record correlation id '" + correlationId + "'");
        }

        String eventType = genericRecord.getSchema().getName();
        String payload = avroSchemaCatalog.toAvroJson(genericRecord);
        Instant now = Instant.now(clock);

        OutboxEvent outboxEvent = new OutboxEvent(id, topic, key, eventType, payload, now);
        return outboxEventRepository.save(outboxEvent);
    }

    private static String extractCorrelationId(GenericRecord record) {
        Object idValue = hasField(record, "eventId") ? record.get("eventId")
            : hasField(record, "commandId") ? record.get("commandId") : null;
        if (idValue == null) {
            throw new IllegalArgumentException("Avro record " + record.getSchema().getFullName() 
                    + " must contain a non-null eventId or commandId");
        }
        return idValue.toString();
    }

    private static boolean hasField(GenericRecord record, String fieldName) {
        return record.getSchema().getField(fieldName) != null;
    }
}
