package com.ride.hailing.platform.trip.adapter.inbound.messaging;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.apache.avro.AvroRuntimeException;
import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.adapter.outbound.messaging.AvroValueConverters;
import com.ride.hailing.platform.trip.application.port.inbound.TripSagaUseCase;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;

@Component
public class TripSagaMessageHandler {

    private static final Set<String> SUPPORTED_SCHEMAS = Set.of(
            "FareEstimated",
            "FinalFareCalculated",
            "PaymentAuthorized",
            "PaymentFailed",
            "PaymentCaptured",
            "DriverReserved",
            "DriverAccepted",
            "DriverRejected",
            "DriverStartedTrip"
    );
    
    private final TripSagaUseCase tripSagaUseCase;

    public TripSagaMessageHandler(TripSagaUseCase tripSagaUseCase) {
        this.tripSagaUseCase = tripSagaUseCase;
    }

    public void handle(GenericRecord record) {
        Objects.requireNonNull(record, "record must not be null");

        String schemaName = record.getSchema().getName();
        if (!SUPPORTED_SCHEMAS.contains(schemaName)) {
            throw new InvalidInboundMessageException("Unsupported inbound saga schema: " 
                            + record.getSchema().getFullName());
        }
        UUID messageId;
        TripId tripId;
        try {
            messageId = uuid(record, "eventId");
            tripId = new TripId(uuid(record, "tripId"));
        } catch (AvroRuntimeException | IllegalArgumentException e) {
            throw new InvalidInboundMessageException("Invalid inbound saga message " 
                            + record.getSchema().getFullName(), e);
        }
        
        try {
            switch (schemaName) {
                case "FareEstimated" -> {
                    Money fare = AvroValueConverters.fromMinorAmount(
                        longValue(record, "estimatedFareMinor"),
                        stringValue(record, "currency")
                    );
                    tripSagaUseCase.onFareEstimated(messageId, tripId, fare);
                }
                case "FinalFareCalculated" -> {
                    Money finalFare = AvroValueConverters.fromMinorAmount(
                        longValue(record, "finalFareMinor"),
                        stringValue(record, "currency")
                    );
                    tripSagaUseCase.onFinalFareCalculated(messageId, tripId, finalFare);
                }
                case "PaymentAuthorized" -> tripSagaUseCase.onPaymentAuthorized(
                        messageId, tripId, uuid(record, "authorizationId"));
                case "PaymentFailed" -> tripSagaUseCase.onPaymentFailed(
                        messageId, tripId, stringValue(record, "reason"));
                case "PaymentCaptured" -> {
                    Money captured = AvroValueConverters.fromMinorAmount(
                        longValue(record, "capturedAmountMinor"),
                        stringValue(record, "currency")
                    );
                    tripSagaUseCase.onPaymentCaptured(messageId, tripId, captured);
                }
                case "DriverReserved" -> tripSagaUseCase.onDriverReserved(
                        messageId, tripId, uuid(record, "driverId"));
                case "DriverAccepted" -> tripSagaUseCase.onDriverAccepted(
                        messageId, tripId);
                case "DriverRejected" -> tripSagaUseCase.onDriverRejectedOrTimedOut(
                        messageId, tripId, stringValue(record, "reason"));
                case "DriverStartedTrip" -> tripSagaUseCase.onDriverStartedTrip(messageId, tripId);
                default -> throw new IllegalArgumentException("Unsupported inbound saga schema: " + schemaName);
            }
        } catch (AvroRuntimeException | IllegalArgumentException e) {
            throw new InvalidInboundMessageException("Invalid inbound saga message " 
                        + record.getSchema().getFullName(), e);
        }
    }

    private static UUID uuid(GenericRecord record, String field) {
        return UUID.fromString(stringValue(record, field));
    }

    private static String stringValue(GenericRecord record, String field) {
        Object value = record.get(field);
        if (value == null) throw new IllegalArgumentException("Missing required field: " + field);
        return value.toString();
    }

    private static long longValue(GenericRecord record, String field) {
        Object value = record.get(field);
        if (value instanceof Number number) return number.longValue();
        throw new IllegalArgumentException("Expected numeric field for: " + field);
    }
}
