package com.ride.hailing.platform.matching.adapter.inbound.streams;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;

import com.ride.hailing.platform.matching.application.port.inbound.MatchingUseCase;
import com.ride.hailing.platform.matching.domain.model.GeoPoint;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MatchingMessageHandler {

    private final MatchingUseCase matchingUseCase;

    public MatchingMessageHandler(MatchingUseCase matchingUseCase) {
        this.matchingUseCase = matchingUseCase;
    }

    public void handle(GenericRecord record) {
        String type = record.getSchema().getName();
        switch (type) {
            case "RequestDriverMatch" -> handleRequestDriverMatch(record);
            case "ReleaseReservation" -> handleReleaseReservation(record);
            case "DriverLocationUpdated" -> handleDriverLocationUpdated(record);
            case "DriverEndedTrip" -> handleDriverEndedTrip(record);
            default -> log.debug("Ignoring {}", type);
        }
    }

    private void handleRequestDriverMatch(GenericRecord record) {
        UUID commandId;
        UUID tripId;
        GeoPoint pickup;
        try {
            commandId = uuid(record, "commandId");
            tripId = uuid(record, "tripId");
            pickup = pickup(record);
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw malformed("RequestDriverMatch", e);
        }
        matchingUseCase.requestMatch(commandId, tripId, pickup);
    }

    private void handleReleaseReservation(GenericRecord record) {
        UUID commandId;
        UUID tripId;
        UUID driverId;
        try {
            commandId = uuid(record, "commandId");
            tripId = uuid(record, "tripId");
            driverId = uuid(record, "driverId");
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw malformed("ReleaseReservation", e);
        }
        matchingUseCase.releaseReservation(commandId, tripId, driverId);
    }

    private void handleDriverLocationUpdated(GenericRecord record) {
        UUID driverId;
        GeoPoint geoPoint;
        Instant observedAt;
        try {
            driverId = uuid(record, "driverId");
            geoPoint = new GeoPoint(number(record, "lat").doubleValue(), 
                    number(record, "lng").doubleValue());
            observedAt = Instant.ofEpochMilli(
                        number(record, "occurredAt").longValue());
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw malformed("DriverLocationUpdated", e);
        }
        matchingUseCase.updateDriverLocation(driverId, geoPoint, observedAt);;
    }

    private void handleDriverEndedTrip(GenericRecord record) {
        UUID eventId;
        UUID tripId;
        UUID driverId;
        try {
            eventId = uuid(record, "eventId");
            tripId = uuid(record, "tripId");
            driverId = uuid(record, "driverId");
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw malformed("DriverEndedTrip", e);
        }
        matchingUseCase.completeTrip(eventId, tripId, driverId);
    }

    private GeoPoint pickup(GenericRecord record) {
        Object raw = record.get("waypoints");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new InvalidInboundMessageException("Missing required field: waypoints");
        }
        GenericRecord first = list.stream()
                .map(item -> (GenericRecord) item)
                .min(Comparator.comparing(waypoint -> number(waypoint, "sequence").intValue()))
                .orElseThrow();
        return new GeoPoint(number(first, "lat").doubleValue(), 
                    number(first, "lng").doubleValue());
    }
    
    private static InvalidInboundMessageException malformed(String type, RuntimeException e) {
        return new InvalidInboundMessageException("Malformed " + type + ": " + e.getMessage(), e);
    }

    private static UUID uuid(GenericRecord record, String field) {
        return UUID.fromString(string(record, field));
    }

    private static String string(GenericRecord record, String field) {
        Object value = record.get(field);
        if (value == null) throw new InvalidInboundMessageException("Missing required field: " + field);
        return value.toString();
    }

    private static Number number(GenericRecord record, String field) {
        Object value = record.get(field);
        if (value instanceof Number number) return number;
        throw new InvalidInboundMessageException("Expected numeric field: " + field);
    }
}
