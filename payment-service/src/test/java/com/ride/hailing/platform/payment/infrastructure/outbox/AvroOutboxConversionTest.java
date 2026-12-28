package com.ride.hailing.platform.payment.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

public class AvroOutboxConversionTest {
    
    private final AvroSchemaCatalog schemaCatalog = new AvroSchemaCatalog();

    @Test
    void paymentAuthorizedRoundTripsThroughAvroJson() {
        Schema schema = schemaCatalog.schemaFor("PaymentAuthorized");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", UUID.randomUUID().toString());
        record.put("authorizationId", UUID.randomUUID().toString());
        record.put("tripId", UUID.randomUUID().toString());
        record.put("occurredAt", Instant.parse("2026-12-27T10:00:00Z").toEpochMilli());

        GenericRecord decoded = schemaCatalog.fromAvroJson(
            "PaymentAuthorized", schemaCatalog.toAvroJson(record));

        assertThat(decoded).isEqualTo(record);
    }

    @Test
    void paymentFailedRoundTripsThroughAvroJson() {
        Schema schema = schemaCatalog.schemaFor("PaymentFailed");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", UUID.randomUUID().toString());
        record.put("tripId", UUID.randomUUID().toString());
        record.put("reason", "CARD_DECLINED");
        record.put("occurredAt", Instant.parse("2026-12-27T10:20:00Z").toEpochMilli());

        GenericRecord decoded = schemaCatalog.fromAvroJson(
            "PaymentFailed", schemaCatalog.toAvroJson(record));

        assertThat(decoded).isEqualTo(record);
    }

    @Test
    void unknownSchemaNameThrowsOnDecode() {
        assertThatThrownBy(() -> schemaCatalog.fromAvroJson("PaymentVoided", "{}"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void malformedJsonThrowsOnDecode() {
        assertThatThrownBy(() -> schemaCatalog.fromAvroJson("PaymentFailed", "{not-valid-json"))
                .isInstanceOf(RuntimeException.class);
    }
}
