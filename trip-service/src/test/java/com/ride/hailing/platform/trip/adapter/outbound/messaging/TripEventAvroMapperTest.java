package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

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
import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class TripEventAvroMapperTest {
    
    private final AvroSchemaCatalog avroSchemaCatalog = new AvroSchemaCatalog();
    private final TripEventAvroMapper tripEventAvroMapper = new TripEventAvroMapper(avroSchemaCatalog);

    private GenericRecord roundTrip(UUID eventId, TripEvent tripEvent) {
        GenericRecord record = tripEventAvroMapper.toRecord(eventId, tripEvent);
        String json = avroSchemaCatalog.toAvroJson(record);

        GenericRecord decoded = avroSchemaCatalog.fromAvroJson(
            record.getSchema().getName(), json);
        assertThat(decoded.get("eventId").toString()).isEqualTo(eventId.toString());
        assertThat(decoded.get("occurredAt")).isEqualTo(tripEvent.getOccurredAt().toEpochMilli());
        assertThat(decoded.get("tripId").toString()).isEqualTo(tripEvent.getTripId().value().toString());
        return decoded;
    }

    @Test
    void tripRequestedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID riderId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:00:00Z");

        List<Waypoint> waypoints = List.of(
                new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
                new Waypoint(1, WaypointType.DROPOFF, new Location(12.9352, 77.6245))
        );
        TripRequested event = new TripRequested(tripId, occurredAt, riderId, paymentMethodId, waypoints);

        GenericRecord decoded = roundTrip(eventId, event);

        assertThat(decoded.get("riderId").toString()).isEqualTo(riderId.toString());
        assertThat(decoded.get("paymentMethodId").toString()).isEqualTo(paymentMethodId.toString());
        assertThat((List<?>) decoded.get("waypoints")).hasSize(2);
    }

    @Test
    void tripFareEstimatedRoundTripAndCurrencyScale() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-23T10:01:00Z");

        TripFareEstimated event1 = new TripFareEstimated(
                tripId, occurredAt, Money.of("1500", "JPY"));
        GenericRecord decoded1 = roundTrip(eventId, event1);
        assertThat(decoded1.get("estimatedFareMinor")).isEqualTo(1500L);
    
        TripFareEstimated event2 = new TripFareEstimated(
                tripId, occurredAt, Money.of("1.500", "KWD"));
        GenericRecord decoded2 = roundTrip(eventId, event2);
        assertThat(decoded2.get("estimatedFareMinor")).isEqualTo(1500L);
    }

    @Test
    void tripPaymentAuthorizedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:02:00Z");

        TripPaymentAuthorized event = new TripPaymentAuthorized(tripId, occurredAt, authId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("authorizationId").toString()).isEqualTo(authId.toString());
    }

    @Test
    void tripDriverReservedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:03:00Z");

        TripDriverReserved event = new TripDriverReserved(tripId, occurredAt, driverId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("driverId").toString()).isEqualTo(driverId.toString());
    }

    @Test
    void tripDriverReleasedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:04:00Z");

        TripDriverReleased event = new TripDriverReleased(tripId, occurredAt, driverId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("driverId").toString()).isEqualTo(driverId.toString());
    }

    @Test
    void tripConfirmedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();
        UUID riderId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:05:00Z");

        TripConfirmed event = new TripConfirmed(tripId, occurredAt, riderId, driverId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("driverId").toString()).isEqualTo(driverId.toString());
        assertThat(decoded.get("riderId").toString()).isEqualTo(riderId.toString());
    }

    @Test
    void tripStartedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-23T10:06:00Z");

        TripStarted event = new TripStarted(tripId, occurredAt);

        roundTrip(eventId, event);
    }

    @Test
    void tripCompletedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:07:00Z");

        TripCompleted event = new TripCompleted(tripId, occurredAt, Money.of("31.75", "INR"), authId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("authorizationId").toString()).isEqualTo(authId.toString());
        assertThat(decoded.get("finalFareMinor")).isEqualTo(3175L);
        assertThat(decoded.get("currency").toString()).isEqualTo("INR");
    }

    @Test
    void tripCancelledRoundTripWithNullOptionals() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        Instant occurredAt = Instant.parse("2026-12-23T10:08:00Z");

        TripCancelled event = new TripCancelled(tripId, occurredAt, "rider_cancelled", null, null);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("reason").toString()).isEqualTo("rider_cancelled");
        assertThat(decoded.get("authorizationId")).isNull();
        assertThat(decoded.get("driverId")).isNull();
    }

    @Test
    void tripFailedRoundTrip() {
        UUID eventId = UUID.randomUUID();
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T10:09:00Z");

        TripFailed event = new TripFailed(tripId, occurredAt, "payment_declined", authId, driverId);

        GenericRecord decoded = roundTrip(eventId, event);
        assertThat(decoded.get("reason").toString()).isEqualTo("payment_declined");
        assertThat(decoded.get("authorizationId").toString()).isEqualTo(authId.toString());
        assertThat(decoded.get("driverId").toString()).isEqualTo(driverId.toString());
    }

    @Test
    void unmappedEventTypeThrowsIllegalArgumentException() {
        TripEvent unknown = new TripEvent() {
            @Override
            public TripId getTripId() {
                return new TripId(UUID.randomUUID());
            }

            @Override
            public Instant getOccurredAt() {
                return Instant.now();
            }
        };

        assertThatThrownBy(() -> tripEventAvroMapper.toRecord(UUID.randomUUID(), unknown))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
