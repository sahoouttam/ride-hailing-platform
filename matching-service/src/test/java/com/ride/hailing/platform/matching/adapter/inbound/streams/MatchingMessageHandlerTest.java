package com.ride.hailing.platform.matching.adapter.inbound.streams;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.matching.application.port.inbound.MatchingUseCase;
import com.ride.hailing.platform.matching.domain.model.GeoPoint;

public class MatchingMessageHandlerTest {
    
    private static final Schema WAYPOINT = SchemaBuilder.record("Waypoint").namespace("test")
            .fields().requiredDouble("lat").requiredDouble("lng").requiredInt("sequence").endRecord();

    private static final Schema REQUEST_DRIVER_MATCH = SchemaBuilder.record("RequestDriverMatch").namespace("test")
            .fields().requiredString("commandId").requiredString("tripId")
            .name("waypoints").type().array().items(WAYPOINT).noDefault()
            .endRecord();

    private static final Schema RELEASE_RESERVATION = SchemaBuilder.record("ReleaseReservation").namespace("test")
            .fields().requiredString("commandId").requiredString("tripId").requiredString("driverId").endRecord();

    private static final Schema DRIVER_LOCATION = SchemaBuilder.record("DriverLocationUpdated").namespace("test")
            .fields().requiredString("eventId").requiredLong("occurredAt").requiredString("driverId")
            .requiredDouble("lat").requiredDouble("lng").endRecord();

    private static final Schema DRIVER_ENDED_TRIP = SchemaBuilder.record("DriverEndedTrip").namespace("test")
            .fields().requiredString("eventId").requiredString("tripId").requiredString("driverId").endRecord();

    private static final Schema DRIVER_ACCEPTED = SchemaBuilder.record("DriverAccepted").namespace("test")
            .fields().requiredString("eventId").endRecord();

    private MatchingUseCase matchingUseCase;
    private MatchingMessageHandler messageHandler;
    private final UUID messageId = UUID.randomUUID();
    private final UUID tripId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        matchingUseCase = mock(MatchingUseCase.class);
        messageHandler = new MatchingMessageHandler(matchingUseCase);
    }

    private GenericRecord waypoint(double lat, double lng, int sequence) {
        GenericRecord waypoint = new GenericData.Record(WAYPOINT);
        waypoint.put("lat", lat);
        waypoint.put("lng", lng);
        waypoint.put("sequence", sequence);
        return waypoint;
    }

    @Test
    void requestDriverMatchUsesTheFirstWaypointAsPickup() {
        GenericRecord record = new GenericData.Record(REQUEST_DRIVER_MATCH);
        record.put("commandId", messageId.toString());
        record.put("tripId", tripId.toString());
        record.put("waypoints", List.of(
            waypoint(12.9352, 77.6245, 1), 
            waypoint(12.9716, 77.5946, 0))
        );

        messageHandler.handle(record);
        verify(matchingUseCase).requestMatch(messageId, tripId, 
                new GeoPoint(12.9716, 77.5946));
    }

    @Test
    void releaseReservationCallsTheUseCase() {
        GenericRecord record = new GenericData.Record(RELEASE_RESERVATION);
        record.put("commandId", messageId.toString());
        record.put("tripId", tripId.toString());
        record.put("driverId", driverId.toString());

        messageHandler.handle(record);
        verify(matchingUseCase).releaseReservation(messageId, tripId, driverId);
    }

    @Test
    void driverLocationUpdatedUsesTheEventTimeAsObservedAt() {
        Instant occurredAt = Instant.parse("2027-01-01T10:00:00Z");
        GenericRecord record = new GenericData.Record(DRIVER_LOCATION);
        record.put("eventId", messageId.toString());
        record.put("occurredAt", occurredAt.toEpochMilli());
        record.put("driverId", driverId.toString());
        record.put("lat", 12.9716);
        record.put("lng", 77.5946);

        messageHandler.handle(record);
        verify(matchingUseCase).updateDriverLocation(driverId, 
                new GeoPoint(12.9716, 77.5946), occurredAt);
    }

    @Test
    void driverEndedTripCompletesTheTrip() {
        GenericRecord record = new GenericData.Record(DRIVER_ENDED_TRIP);
        record.put("eventId", messageId.toString());
        record.put("tripId", tripId.toString());
        record.put("driverId", driverId.toString());

        messageHandler.handle(record);
        verify(matchingUseCase).completeTrip(messageId, tripId, driverId);
    }

    @Test
    void otherEventsAreIgnored() {
        GenericRecord record = new GenericData.Record(DRIVER_ACCEPTED);
        record.put("eventId", messageId.toString());

        messageHandler.handle(record);

        verifyNoInteractions(matchingUseCase);
    }

    @Test
    void malformedIdIsAnInvalidInboundMessage() {
        GenericRecord record = new GenericData.Record(RELEASE_RESERVATION);
        record.put("commandId", "not-a-uuid");
        record.put("tripId", tripId.toString());
        record.put("driverId", driverId.toString());

        assertThatThrownBy(() -> messageHandler.handle(record))
                    .isInstanceOf(InvalidInboundMessageException.class);
        verifyNoInteractions(matchingUseCase);
    }

    @Test
    void emptyWaypointsIsAnInvalidInboundMessage() {
        GenericRecord record = new GenericData.Record(REQUEST_DRIVER_MATCH);
        record.put("commandId", messageId.toString());
        record.put("tripId", tripId.toString());
        record.put("waypoints", List.of());

        assertThatThrownBy(() -> messageHandler.handle(record))
                    .isInstanceOf(InvalidInboundMessageException.class);
    }

    @Test
    void outOfRangeCoordinatesAreAnInvalidInboundMessage() {
        GenericRecord record = new GenericData.Record(DRIVER_LOCATION);
        record.put("eventId", messageId.toString());
        record.put("occurredAt", 1L);
        record.put("driverId", driverId.toString());
        record.put("lat", 95.0);
        record.put("lng", 77.5946);

        assertThatThrownBy(() -> messageHandler.handle(record))
                    .isInstanceOf(InvalidInboundMessageException.class);
    }
}
