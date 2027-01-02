package com.ride.hailing.platform.matching.adapter.outbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.matching.domain.event.DriverReserved;
import com.ride.hailing.platform.matching.domain.event.MatchFailed;
import com.ride.hailing.platform.matching.domain.event.MatchingEvent;

public class MatchingEventAvroMapperTest {
    
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    private final MatchingEventAvroMapper avroMapper = new MatchingEventAvroMapper();
    private final UUID eventId = UUID.randomUUID();
    private final UUID tripId = UUID.randomUUID();
    private final UUID driverId = UUID.randomUUID();

    @Test
    void mapsDriverReserved() {
        DriverReserved driverReserved = new DriverReserved(tripId, driverId, NOW);
        GenericRecord record = avroMapper.toRecord(eventId, driverReserved);
        
        assertThat(record.getSchema().getName()).isEqualTo("DriverReserved");
        assertThat(record.get("eventId")).isEqualTo(eventId.toString());
        assertThat(record.get("occurredAt")).isEqualTo(NOW.toEpochMilli());
        assertThat(record.get("tripId")).isEqualTo(tripId.toString());
        assertThat(record.get("driverId")).isEqualTo(driverId.toString());
    }

    @Test
    void mapsMatchFailed() {
        MatchFailed matchFailed = new MatchFailed(tripId, "NO_DRIVER_AVAILABLE", NOW);
        GenericRecord record = avroMapper.toRecord(eventId, matchFailed);
        
        assertThat(record.getSchema().getName()).isEqualTo("MatchFailed");
        assertThat(record.get("tripId")).isEqualTo(tripId.toString());
        assertThat(record.get("reason")).isEqualTo("NO_DRIVER_AVAILABLE");
    }

    @Test
    void unsupportedEventTypeThrows() {
        MatchingEvent unknown = new MatchingEvent() {
            @Override
            public UUID getTripId() {
                return tripId;
            }

            @Override
            public Instant getOccurredAt() {
                return NOW;
            }
        };

        assertThatThrownBy(() -> avroMapper.toRecord(eventId, unknown))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
