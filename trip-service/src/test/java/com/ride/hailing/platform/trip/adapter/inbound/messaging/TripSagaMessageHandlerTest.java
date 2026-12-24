package com.ride.hailing.platform.trip.adapter.inbound.messaging;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ride.hailing.platform.trip.application.port.inbound.TripSagaUseCase;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;

@ExtendWith(MockitoExtension.class)
public class TripSagaMessageHandlerTest {
    
    private final AvroSchemaCatalog avroSchemaCatalog = new AvroSchemaCatalog();

    @Mock
    private TripSagaUseCase tripSagaUseCase;

    @InjectMocks
    private TripSagaMessageHandler sagaMessageHandler;

    private GenericRecord baseRecord(String schemaName, UUID eventId, TripId tripId, Instant occurredAt) {
        Schema schema = avroSchemaCatalog.schemaFor(schemaName);
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId.toString());
        record.put("occurredAt", occurredAt.toEpochMilli());
        record.put("tripId", tripId.value().toString());
        return record;
    }

    @Test
    void handleFareEstimated() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:00:00Z");

        GenericRecord record = baseRecord("FareEstimated", eventId, tripId, occurredAt);
        record.put("estimatedFareMinor", 3175L);
        record.put("currency", "INR");

        sagaMessageHandler.handle(record);
        verify(tripSagaUseCase).onFareEstimated(
            eventId, tripId, Money.of("31.75", "INR"));
    }

    @Test
    void handleFinalFareCalculated() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:00:00Z");

        GenericRecord record = baseRecord("FinalFareCalculated", eventId, tripId, occurredAt);
        record.put("finalFareMinor", 1500L);
        record.put("currency", "JPY");

        sagaMessageHandler.handle(record);
        verify(tripSagaUseCase).onFinalFareCalculated(
            eventId, tripId, Money.of("1500", "JPY"));
    }

    @Test
    void handlePaymentAuthorized() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-24T08:02:00Z");

        GenericRecord record = baseRecord("PaymentAuthorized", eventId, tripId, occurredAt);
        record.put("authorizationId", authId.toString());

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onPaymentAuthorized(eventId, tripId, authId);
    }

    @Test
    void handlePaymentFailed() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:03:00Z");

        GenericRecord record = baseRecord("PaymentFailed", eventId, tripId, occurredAt);
        record.put("reason", "insufficient_funds");

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onPaymentFailed(eventId, tripId, "insufficient_funds");
    }

    @Test
    void handlePaymentCaptured() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:04:00Z");

        GenericRecord record = baseRecord("PaymentCaptured", eventId, tripId, occurredAt);
        record.put("capturedAmountMinor", 3175L);
        record.put("currency", "INR");

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onPaymentCaptured(
                eventId, tripId, Money.of("31.75", "INR"));
    }

    @Test
    void handleDriverReserved() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-24T08:05:00Z");

        GenericRecord record = baseRecord("DriverReserved", eventId, tripId, occurredAt);
        record.put("driverId", driverId.toString());

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onDriverReserved(eventId, tripId, driverId);
    }

    @Test
    void handleDriverAccepted() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-24T08:06:00Z");

        GenericRecord record = baseRecord("DriverAccepted", eventId, tripId, occurredAt);
        record.put("driverId", driverId.toString());

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onDriverAccepted(eventId, tripId);
    }

    @Test
    void handleDriverRejected() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-24T08:07:00Z");

        GenericRecord record = baseRecord("DriverRejected", eventId, tripId, occurredAt);
        record.put("driverId", driverId.toString());
        record.put("reason", "timed_out");

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onDriverRejectedOrTimedOut(eventId, tripId, "timed_out");
    }

    @Test
    void handleDriverStartedTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-24T08:08:00Z");

        GenericRecord record = baseRecord("DriverStartedTrip", eventId, tripId, occurredAt);
        record.put("driverId", driverId.toString());

        sagaMessageHandler.handle(record);

        verify(tripSagaUseCase).onDriverStartedTrip(eventId, tripId);
    }

    @Test
    void handleUnknownSchemaThrowsInvalidInboundMessageException() {
        Schema unknownSchema = Schema.createRecord("UnknownEvent", null, "com.example", false);
        unknownSchema.setFields(java.util.List.of(
                new Schema.Field("payload", Schema.create(Schema.Type.STRING), null, null)
        ));
        GenericRecord record = new GenericData.Record(unknownSchema);
        record.put("payload", "x");

        assertThatThrownBy(() -> sagaMessageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(tripSagaUseCase);
    }

    @Test
    void handleMalformedEventIdThrowsInvalidInboundMessageException() {
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:03:00Z");

        Schema schema = avroSchemaCatalog.schemaFor("PaymentFailed");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", "not-a-uuid");
        record.put("occurredAt", occurredAt.toEpochMilli());
        record.put("tripId", tripId.value().toString());
        record.put("reason", "insufficient_funds");

        assertThatThrownBy(() -> sagaMessageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(tripSagaUseCase);
    }

    @Test
    void handleMissingRequiredFieldThrowsInvalidInboundMessageException() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-24T08:03:00Z");

        Schema incompleteSchema = Schema.createRecord("PaymentFailed", null, "com.ride.hailing.platform.payment.events", false);
        incompleteSchema.setFields(java.util.List.of(
                new Schema.Field("eventId", Schema.create(Schema.Type.STRING), null, null),
                new Schema.Field("occurredAt", Schema.create(Schema.Type.LONG), null, null),
                new Schema.Field("tripId", Schema.create(Schema.Type.STRING), null, null)
        ));
        GenericRecord record = new GenericData.Record(incompleteSchema);
        record.put("eventId", eventId.toString());
        record.put("occurredAt", occurredAt.toEpochMilli());
        record.put("tripId", tripId.value().toString());

        assertThatThrownBy(() -> sagaMessageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(tripSagaUseCase);
    }
}
