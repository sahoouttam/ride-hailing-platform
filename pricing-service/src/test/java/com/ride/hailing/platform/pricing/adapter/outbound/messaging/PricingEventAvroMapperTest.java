package com.ride.hailing.platform.pricing.adapter.outbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.pricing.domain.event.FareEstimated;
import com.ride.hailing.platform.pricing.domain.event.FinalFareCalculated;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.domain.model.Money;
import com.ride.hailing.platform.pricing.infrastructure.outbox.AvroSchemaCatalog;

public class PricingEventAvroMapperTest {
    
    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");

    private PricingEventAvroMapper avroMapper;
    private final UUID eventId = UUID.randomUUID();
    private final UUID tripId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        avroMapper = new PricingEventAvroMapper(new AvroSchemaCatalog());
    }

    @Test
    void mapsFareEstimated() {
        Money estimatedFare = Money.ofMinor(25_000, "INR");
        FareEstimated fareEstimated = new FareEstimated(tripId, estimatedFare, NOW);
        GenericRecord record = avroMapper.toRecord(eventId, fareEstimated);

        assertThat(record.getSchema().getName()).isEqualTo("FareEstimated");
        assertThat(record.get("eventId")).isEqualTo(eventId.toString());
        assertThat(record.get("occurredAt")).isEqualTo(NOW.toEpochMilli());
        assertThat(record.get("tripId")).isEqualTo(tripId.toString());
        assertThat(record.get("estimatedFareMinor")).isEqualTo(25_000L);
        assertThat(record.get("currency")).isEqualTo("INR");
    }

    @Test
    void mapsFinalFareCalculated() {
        Money finalFare = Money.ofMinor(27_500, "INR");
        FinalFareCalculated finalFareCalculated = new FinalFareCalculated(tripId, finalFare, NOW);
        GenericRecord record = avroMapper.toRecord(eventId, finalFareCalculated);

        assertThat(record.getSchema().getName()).isEqualTo("FinalFareCalculated");
        assertThat(record.get("tripId")).isEqualTo(tripId.toString());
        assertThat(record.get("finalFareMinor")).isEqualTo(27_500L);
        assertThat(record.get("currency")).isEqualTo("INR");
    }

    @Test
    void unsupportedEventTypeThrows() {
        PricingEvent unknown = new PricingEvent() {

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
