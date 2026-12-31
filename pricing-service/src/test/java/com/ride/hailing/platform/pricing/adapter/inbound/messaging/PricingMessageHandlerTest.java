package com.ride.hailing.platform.pricing.adapter.inbound.messaging;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.pricing.application.port.inbound.PricingUseCase;
import com.ride.hailing.platform.pricing.domain.model.Distance;
import com.ride.hailing.platform.pricing.domain.model.GeoPoint;

public class PricingMessageHandlerTest {
    
    private static final Schema WAYPOINT = SchemaBuilder.record("Waypoint").namespace("test")
            .fields().requiredDouble("lat").requiredDouble("lng").requiredInt("sequence").endRecord();

    private static final Schema TRIP_REQUESTED = SchemaBuilder.record("TripRequested").namespace("test")
            .fields().requiredString("eventId").requiredString("tripId")
            .name("waypoints").type().array().items(WAYPOINT).noDefault()
            .endRecord();

    private static final Schema DRIVER_ENDED_TRIP = SchemaBuilder.record("DriverEndedTrip").namespace("test")
            .fields().requiredString("eventId").requiredString("tripId")
            .requiredLong("distanceMeters").requiredLong("durationSeconds").endRecord();

    private static final Schema TRIP_FARE_ESTIMATED = SchemaBuilder.record("TripFareEstimated").namespace("test")
            .fields().requiredString("eventId").endRecord();

    private PricingUseCase pricingUseCase;
    private PricingMessageHandler pricingMessageHandler;
    private final UUID eventId = UUID.randomUUID();
    private final UUID tripId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        pricingUseCase = mock(PricingUseCase.class);
        pricingMessageHandler = new PricingMessageHandler(pricingUseCase);
    }

    private GenericRecord waypoint(double lat, double lng, int sequence) {
        GenericRecord waypoint = new GenericData.Record(WAYPOINT);
        waypoint.put("lat", lat);
        waypoint.put("lng", lng);
        waypoint.put("sequence", sequence);
        return waypoint;
    }

    @Test
    void tripRequestedCallsEstimateFareWithWaypointsInSequenceOrder() {
        GenericRecord record = new GenericData.Record(TRIP_REQUESTED);
        record.put("eventId", eventId.toString());
        record.put("tripId", tripId.toString());
        record.put("waypoints", List.of(
            waypoint(12.9352, 77.6245, 1), 
            waypoint(12.9716, 77.5946, 0)));
        pricingMessageHandler.handle(record);

        verify(pricingUseCase).estimateFare(eventId, tripId, List.of(
            new GeoPoint(12.9716, 77.5946), 
            new GeoPoint(12.9352, 77.6245)));
    }

    @Test
    void driverEndedTripCallsFinalizeFare() {
        GenericRecord record = new GenericData.Record(DRIVER_ENDED_TRIP);
        record.put("eventId", eventId.toString());
        record.put("tripId", tripId.toString());
        record.put("distanceMeters", 10_000L);
        record.put("durationSeconds", 1_200L);

        pricingMessageHandler.handle(record);
        verify(pricingUseCase).finalizeFare(eventId, tripId, 
                Distance.ofMeters(10_000), Duration.ofMinutes(20));
    }

    @Test
    void otherEventsAreIgnored() {
        GenericRecord record = new GenericData.Record(TRIP_FARE_ESTIMATED);
        record.put("eventId", eventId.toString());

        pricingMessageHandler.handle(record);

        verifyNoInteractions(pricingUseCase);
    }

    @Test
    void malformedTripIdIsInvalidInboundMessage() {
        GenericRecord record = new GenericData.Record(TRIP_REQUESTED);
        record.put("eventId", eventId.toString());
        record.put("tripId", "not-a-uuid");
        record.put("waypoints", List.of(waypoint(12.9716, 77.5946, 0)));

        assertThatThrownBy(() -> pricingMessageHandler.handle(record))
                .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(pricingUseCase);
    }

    @Test
    void missingWaypointsIsInvalidInboundMessage() {
        GenericRecord record = new GenericData.Record(TRIP_REQUESTED);
        record.put("eventId", eventId.toString());
        record.put("tripId", tripId.toString());
        record.put("waypoints", List.of());

        assertThatThrownBy(() -> pricingMessageHandler.handle(record))
            .isInstanceOf(InvalidInboundMessageException.class);
    }
}
