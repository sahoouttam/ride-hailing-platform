package com.ride.hailing.platform.matching.adapter.outbound.messaging;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;

import com.ride.hailing.platform.matching.domain.event.DriverReserved;
import com.ride.hailing.platform.matching.domain.event.MatchFailed;
import com.ride.hailing.platform.matching.domain.event.MatchingEvent;

public class MatchingEventAvroMapper {
    
    private final Schema driverReservedSchema = load("avro/events/DriverReserved.avsc");
    private final Schema matchFailedSchema = load("avro/events/MatchFailed.avsc");

    public GenericRecord toRecord(UUID eventId, MatchingEvent matchingEvent) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(matchingEvent, "event must not be null");

        String eventIdStr = eventId.toString();

        return switch(matchingEvent) {
            case DriverReserved event -> mapDriverReserved(eventIdStr, event);
            case MatchFailed event -> mapMatchFailed(eventIdStr, event);
            default -> throw new IllegalArgumentException(
                "Unsupported MatchingEvent type: "+ 
                    matchingEvent.getClass().getName());
        };
    }

    private GenericRecord mapDriverReserved(String eventId, DriverReserved event) {
        GenericRecord record = new GenericData.Record(driverReservedSchema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("driverId", event.getDriverId().toString());
        return record;
    }

    private GenericRecord mapMatchFailed(String eventId, MatchFailed event) {
        GenericRecord record = new GenericData.Record(matchFailedSchema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("reason", event.getReason());
        return record;
    }

    private static Schema load(String path) {
        try (InputStream inputStream = MatchingEventAvroMapper.class.getClassLoader().getResourceAsStream(path)) {
            if (inputStream == null) {
                throw new IllegalStateException("Schema not found on classpath: " + path);
            }
            return new Schema.Parser().parse(inputStream);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
