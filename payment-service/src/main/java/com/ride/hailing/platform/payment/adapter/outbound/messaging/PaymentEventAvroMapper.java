package com.ride.hailing.platform.payment.adapter.outbound.messaging;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.payment.domain.event.PaymentAuthorized;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptureFailed;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptured;
import com.ride.hailing.platform.payment.domain.event.PaymentDeclined;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;
import com.ride.hailing.platform.payment.domain.event.PaymentVoided;
import com.ride.hailing.platform.payment.infrastructure.outbox.AvroSchemaCatalog;

@Component
public class PaymentEventAvroMapper {
    
    private final AvroSchemaCatalog avroSchemaCatalog;

    public PaymentEventAvroMapper(AvroSchemaCatalog avroSchemaCatalog) {
        this.avroSchemaCatalog = avroSchemaCatalog;
    }

    public Optional<GenericRecord> toRecord(UUID eventId, PaymentEvent paymentEvent) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(paymentEvent, "event must not be null");

        String id = eventId.toString();

        return switch (paymentEvent) {
            case PaymentAuthorized event -> Optional.of(mapAuthorized(id, event));
            case PaymentCaptured event -> Optional.of(mapCaptured(id, event));
            case PaymentDeclined event -> Optional.of(mapFailed(id, event, event.getReason()));
            case PaymentCaptureFailed event -> Optional.of(mapFailed(id, event, event.getReason()));
            case PaymentVoided event -> Optional.empty();
            default -> throw new IllegalArgumentException(
                    "Unsupported PaymentEvent type: " + paymentEvent.getClass().getName());
        };
    }

    private GenericRecord mapAuthorized(String eventId, PaymentAuthorized event) {
        Schema schema = avroSchemaCatalog.schemaFor("PaymentAuthorized");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("authorizationId", event.getPaymentId().value().toString());
        return record;
    }

    private GenericRecord mapCaptured(String eventId, PaymentCaptured event) {
        Schema schema = avroSchemaCatalog.schemaFor("PaymentCaptured");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("capturedAmountMinor", event.getCapturedAmount().getMinorUnits());
        record.put("currency", event.getCapturedAmount().getCurrencyCode());
        return record;
    }

    private GenericRecord mapFailed(String eventId, PaymentEvent event, String reason) {
        Schema schema = avroSchemaCatalog.schemaFor("PaymentFailed");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("reason", reason);
        return record;
    }
}
