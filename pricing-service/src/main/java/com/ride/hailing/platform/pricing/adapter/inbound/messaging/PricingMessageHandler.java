package com.ride.hailing.platform.pricing.adapter.inbound.messaging;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.pricing.application.port.inbound.PricingUseCase;
import com.ride.hailing.platform.pricing.domain.model.Distance;
import com.ride.hailing.platform.pricing.domain.model.GeoPoint;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class PricingMessageHandler {
    
    private final PricingUseCase pricingUseCase;

    public PricingMessageHandler(PricingUseCase pricingUseCase) {
        this.pricingUseCase = pricingUseCase;
    }

    public void handle(GenericRecord record) {
        String type = record.getSchema().getName();
        switch (type) {
            case "TripRequested" -> handleTripRequested(record);
            case "DriverEndedTrip" -> handleDriverEndedTrip(record);
            default -> log.debug("Ignoring {}", type);
        }
    }

    private void handleTripRequested(GenericRecord record) {
        UUID messageId;
        UUID tripId;
        List<GeoPoint> geoPoints;

        try {
            messageId = uuid(record, "eventId");
            tripId = uuid(record, "tripId");
            geoPoints = geoPoints(record);
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new InvalidInboundMessageException("Malformed TripRequested: " + e.getMessage(), e);
        }
        pricingUseCase.estimateFare(messageId, tripId, geoPoints);
    }

    private void handleDriverEndedTrip(GenericRecord record) {
        UUID messageId;
        UUID tripId;
        Distance distance;
        Duration duration;

        try {
            messageId = uuid(record, "eventId");
            tripId = uuid(record, "tripId");
            distance = Distance.ofMeters(number(record, "distanceMeters").longValue());
            duration = Duration.ofSeconds(number(record, "durationSeconds").longValue());
        } catch (InvalidInboundMessageException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new InvalidInboundMessageException("Malformed DriverEndedTrip: " + e.getMessage(), e);
        }
        pricingUseCase.finalizeFare(messageId, tripId, distance, duration);
    }

    private List<GeoPoint> geoPoints(GenericRecord record) {
        Object raw = record.get("waypoints");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            throw new InvalidInboundMessageException("Missing required field: waypoints");
        }

        return list.stream()
                .map(item -> (GenericRecord) item)
                .sorted(Comparator.comparingInt(waypoint -> number(waypoint, "sequence").intValue()))
                .map(waypoint -> new GeoPoint(
                        number(waypoint, "lat").doubleValue(), 
                        number(waypoint, "lng").doubleValue()))
                .collect(Collectors.toList());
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
