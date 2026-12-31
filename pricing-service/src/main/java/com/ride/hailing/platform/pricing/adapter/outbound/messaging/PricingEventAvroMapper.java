package com.ride.hailing.platform.pricing.adapter.outbound.messaging;

import java.util.Objects;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.pricing.domain.event.FareEstimated;
import com.ride.hailing.platform.pricing.domain.event.FinalFareCalculated;
import com.ride.hailing.platform.pricing.domain.event.PricingEvent;
import com.ride.hailing.platform.pricing.infrastructure.outbox.AvroSchemaCatalog;

@Component
public class PricingEventAvroMapper {
    
    private final AvroSchemaCatalog avroSchemaCatalog;

    public PricingEventAvroMapper(AvroSchemaCatalog avroSchemaCatalog) {
        this.avroSchemaCatalog = avroSchemaCatalog;
    }

    public GenericRecord toRecord(UUID eventId, PricingEvent pricingEvent) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(pricingEvent, "event must not be null");

        String eventIdStr = eventId.toString();

        return switch (pricingEvent) {
            case FareEstimated event -> mapFareEstimated(eventIdStr, event);
            case FinalFareCalculated event -> mapFinalFareCalculated(eventIdStr, event);
            default -> throw new IllegalArgumentException("Unsupported PricingEvent type: "
                    + pricingEvent.getClass().getName());
        };
    }

    private GenericRecord mapFareEstimated(String eventId, FareEstimated event) {
        Schema schema = avroSchemaCatalog.schemaFor("FareEstimated");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("estimatedFareMinor", event.getEstimatedFare().getMinorUnits());
        record.put("currency", event.getEstimatedFare().getCurrency());
        return record;
    }

    private GenericRecord mapFinalFareCalculated(String eventId, FinalFareCalculated event) {
        Schema schema = avroSchemaCatalog.schemaFor("FinalFareCalculated");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId);
        record.put("occurredAt", event.getOccurredAt().toEpochMilli());
        record.put("tripId", event.getTripId().toString());
        record.put("finalFareMinor", event.getFinalFare().getMinorUnits());
        record.put("currency", event.getFinalFare().getCurrency());
        return record;
    }
}
