package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.domain.event.TripCancelled;
import com.ride.hailing.platform.trip.domain.event.TripCompleted;
import com.ride.hailing.platform.trip.domain.event.TripConfirmed;
import com.ride.hailing.platform.trip.domain.event.TripDriverReleased;
import com.ride.hailing.platform.trip.domain.event.TripDriverReserved;
import com.ride.hailing.platform.trip.domain.event.TripEvent;
import com.ride.hailing.platform.trip.domain.event.TripFailed;
import com.ride.hailing.platform.trip.domain.event.TripFareEstimated;
import com.ride.hailing.platform.trip.domain.event.TripPaymentAuthorized;
import com.ride.hailing.platform.trip.domain.event.TripRequested;
import com.ride.hailing.platform.trip.domain.event.TripStarted;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;

@Component
public class TripEventAvroMapper {
    
    private final AvroSchemaCatalog avroSchemaCatalog;

    public TripEventAvroMapper(AvroSchemaCatalog avroSchemaCatalog) {
        this.avroSchemaCatalog = avroSchemaCatalog;
    }

    public GenericRecord toRecord(UUID eventId, TripEvent tripEvent) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(tripEvent, "event must not be null");

        String eventIdStr = eventId.toString();

        return switch (tripEvent) {
            case TripRequested event -> mapTripRequested(eventIdStr, event);
            case TripFareEstimated event -> mapTripFareEstimated(eventIdStr, event);
            case TripPaymentAuthorized event -> mapTripPaymentAuthorized(eventIdStr, event);
            case TripDriverReserved event -> mapTripDriverReserved(eventIdStr, event);
            case TripDriverReleased event -> mapTripDriverReleased(eventIdStr, event);
            case TripConfirmed event -> mapTripConfirmed(eventIdStr, event);
            case TripStarted event -> mapTripStarted(eventIdStr, event);
            case TripCompleted event -> mapTripCompleted(eventIdStr, event);
            case TripCancelled event -> mapTripCancelled(eventIdStr, event);
            case TripFailed event -> mapTripFailed(eventIdStr, event);
            default -> throw new IllegalArgumentException("Unsupported TripEvent type: " 
                                    + tripEvent.getClass().getName());
        };
    }

    private GenericRecord mapTripRequested(String eventId, TripRequested tripRequested) {
        Schema schema = avroSchemaCatalog.schemaFor("TripRequested");
        Schema wayPointSchema = schema.getField("waypoints").schema().getElementType();
        List<GenericRecord> waypoints = tripRequested.getWaypoints().stream()
                            .map(waypoint -> toWaypointRecord(wayPointSchema, waypoint))
                            .collect(Collectors.toList());
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripRequested.getOccurredAt().toEpochMilli());
        record.put("tripId", tripRequested.getTripId().value().toString());
        record.put("riderId", tripRequested.getRiderId().toString());
        record.put("paymentMethodId", tripRequested.getPaymentMethodId().toString());
        record.put("waypoints", waypoints);
        return record;
    }

    private GenericRecord mapTripFareEstimated(String eventId, TripFareEstimated tripFareEstimated) {
        Schema schema = avroSchemaCatalog.schemaFor("TripFareEstimated");
        MinorAmount fare = toMinorAmount(tripFareEstimated.getFare());
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripFareEstimated.getOccurredAt().toEpochMilli());
        record.put("tripId", tripFareEstimated.getTripId().value().toString());
        record.put("estimatedFareMinor", fare.minor());
        record.put("currency", fare.currency());
        return record;
    }

    private GenericRecord mapTripPaymentAuthorized(String eventId, TripPaymentAuthorized tripPaymentAuthorized) {
        Schema schema = avroSchemaCatalog.schemaFor("TripPaymentAuthorized");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripPaymentAuthorized.getOccurredAt().toEpochMilli());
        record.put("tripId", tripPaymentAuthorized.getTripId().value().toString());
        record.put("authorizationId", tripPaymentAuthorized.getAuthorizationId().toString());
        return record;
    }

    private GenericRecord mapTripDriverReserved(String eventId, TripDriverReserved tripDriverReserved) {
        Schema schema = avroSchemaCatalog.schemaFor("TripDriverReserved");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripDriverReserved.getOccurredAt().toEpochMilli());
        record.put("tripId", tripDriverReserved.getTripId().value().toString());
        record.put("driverId", tripDriverReserved.getDriverId().toString());
        return record;
    }

    private GenericRecord mapTripDriverReleased(String eventId, TripDriverReleased tripDriverReleased) {
        Schema schema = avroSchemaCatalog.schemaFor("TripDriverReleased");

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripDriverReleased.getOccurredAt().toEpochMilli());
        record.put("tripId", tripDriverReleased.getTripId().value().toString());
        record.put("driverId", tripDriverReleased.getDriverId().toString());
        return record;
    }

    private GenericRecord mapTripConfirmed(String eventId, TripConfirmed tripConfirmed) {
        Schema schema = avroSchemaCatalog.schemaFor("TripConfirmed");

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripConfirmed.getOccurredAt().toEpochMilli());
        record.put("tripId", tripConfirmed.getTripId().value().toString());
        record.put("riderId", tripConfirmed.getRiderId().toString());
        record.put("driverId", tripConfirmed.getDriverId().toString());
        return record;
    }

    private GenericRecord mapTripStarted(String eventId, TripStarted tripStarted) {
        Schema schema = avroSchemaCatalog.schemaFor("TripStarted");

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripStarted.getOccurredAt().toEpochMilli());
        record.put("tripId", tripStarted.getTripId().value().toString());
        return record;
    }

    private GenericRecord mapTripCompleted(String eventId, TripCompleted tripCompleted) {
        Schema schema = avroSchemaCatalog.schemaFor("TripCompleted");
        MinorAmount fare = toMinorAmount(tripCompleted.getFinalFare());

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripCompleted.getOccurredAt().toEpochMilli());
        record.put("tripId", tripCompleted.getTripId().value().toString());
        record.put("authorizationId", tripCompleted.getAuthorizationId().toString());
        record.put("finalFareMinor", fare.minor());
        record.put("currency", fare.currency());
        return record;
    }

    private GenericRecord mapTripCancelled(String eventId, TripCancelled tripCancelled) {
        Schema schema = avroSchemaCatalog.schemaFor("TripCancelled");

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", tripCancelled.getOccurredAt().toEpochMilli());
        record.put("tripId", tripCancelled.getTripId().value().toString());
        record.put("reason", tripCancelled.getReason());
        record.put("authorizationId", tripCancelled.getAuthorizationId() == null ? null : tripCancelled.getAuthorizationId().toString());
        record.put("driverId", tripCancelled.getDriverId() == null ? null : tripCancelled.getDriverId().toString());
        return record;
    }

    private GenericRecord mapTripFailed(String eventId, TripFailed event) {
        Schema schema = avroSchemaCatalog.schemaFor("TripFailed");

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().value().toString());
        record.put("authorizationId", idOrNull(event.getAuthorizationId()));
        record.put("driverId", idOrNull(event.getDriverId()));
        record.put("reason", event.getReason());
        return record;
    }

    private static GenericRecord toWaypointRecord(Schema waypointSchema, Waypoint waypoint) {
        Schema typeSchema = waypointSchema.getField("type").schema();
        String enumName = waypoint.waypointType().name();

        GenericRecord record = new GenericData.Record(waypointSchema);
        record.put("lat", waypoint.location().latitude());
        record.put("lng", waypoint.location().longitude());
        record.put("sequence", waypoint.sequence());
        record.put("type", new GenericData.EnumSymbol(typeSchema, enumName));
        return record;
    }

    private static MinorAmount toMinorAmount(Money money) {
        Objects.requireNonNull(money, "money must not be null");
        Currency currency = money.currency();
        int fractionDigits = Math.max(0, currency.getDefaultFractionDigits());
        BigDecimal scaled = money.amount().movePointRight(fractionDigits);
        long minor = scaled.setScale(0, RoundingMode.HALF_UP).longValueExact();
        return new MinorAmount(minor, currency.getCurrencyCode());
    }

    private static String idOrNull(UUID id) {
        return id == null ? null : id.toString();
    }

    private record MinorAmount(long minor, String currency) {}
}
