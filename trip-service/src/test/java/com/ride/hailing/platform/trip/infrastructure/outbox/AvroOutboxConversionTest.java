package com.ride.hailing.platform.trip.infrastructure.outbox;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericEnumSymbol;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;

import io.confluent.kafka.schemaregistry.client.MockSchemaRegistryClient;
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import io.confluent.kafka.serializers.subject.TopicRecordNameStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class AvroOutboxConversionTest {

    private final AvroSchemaCatalog schemaCatalog = new AvroSchemaCatalog();

    private GenericRecord buildTripRequested(UUID eventId, Instant occurredAt, String promoCode) {
        Schema schema = schemaCatalog.schemaFor("TripRequested");
        Schema waypointSchema = schema.getField("waypoints").schema().getElementType();
        Schema waypointTypeSchema = waypointSchema.getField("type").schema();

        GenericEnumSymbol<?> pickupType = new GenericData.EnumSymbol(waypointTypeSchema, "PICKUP");
        GenericEnumSymbol<?> dropoffType = new GenericData.EnumSymbol(waypointTypeSchema, "DROPOFF");

        GenericRecord pickup = new GenericData.Record(waypointSchema);
        pickup.put("lat", 12.9716);
        pickup.put("lng", 77.5946);
        pickup.put("sequence", 0);
        pickup.put("type", pickupType);

        GenericRecord dropoff = new GenericData.Record(waypointSchema);
        dropoff.put("lat", 12.9352);
        dropoff.put("lng", 77.6245);
        dropoff.put("sequence", 1);
        dropoff.put("type", dropoffType);

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId.toString());
        record.put("occurredAt", occurredAt.toEpochMilli());
        record.put("tripId", "trip-100");
        record.put("riderId", "rider-42");
        record.put("paymentMethodId", "pm-99");
        record.put("waypoints", List.of(pickup, dropoff));
        record.put("promoCode", promoCode);
        return record;
    }

    @Test
    void avroJsonRoundTripPreservesUnionFieldsAndWaypoints() {
        UUID eventId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-23T06:00:00Z");

        GenericRecord withPromo = buildTripRequested(eventId, occurredAt, "SAVE10");
        String jsonWithPromo = schemaCatalog.toAvroJson(withPromo);
        GenericRecord decodedWithPromo = schemaCatalog.fromAvroJson(
                    "TripRequested", jsonWithPromo);

        assertThat(decodedWithPromo.get("eventId").toString()).isEqualTo(eventId.toString());
        assertThat(decodedWithPromo.get("occurredAt")).isEqualTo(occurredAt.toEpochMilli());
        assertThat(decodedWithPromo.get("paymentMethodId").toString()).isEqualTo("pm-99");
        assertThat(decodedWithPromo.get("promoCode").toString()).isEqualTo("SAVE10");
        assertThat((List<?>) decodedWithPromo.get("waypoints")).hasSize(2);

        GenericRecord withoutPromo = buildTripRequested(eventId, occurredAt, null);
        String jsonWithoutPromo = schemaCatalog.toAvroJson(withoutPromo);
        GenericRecord decodedWithoutPromo = schemaCatalog.fromAvroJson(
                    "TripRequested", jsonWithoutPromo);
        assertThat(decodedWithoutPromo.get("promoCode")).isNull();
    }

    @Test
    void fromAvroJsonMissingRequiredFieldThrowsAvroPayloadException() {
        String missingPaymentMethod = """
                {
                  "eventId": "evt-1",
                  "occurredAt": 1766470800000,
                  "tripId": "trip-100",
                  "riderId": "rider-42",
                  "waypoints": [],
                  "promoCode": null
                }
                """;

        assertThatThrownBy(() -> schemaCatalog.fromAvroJson("TripRequested", missingPaymentMethod))
                .isInstanceOf(AvroPayloadException.class);
    }
    
    @Test
    void confluentSerializerDeserializerRoundTripTopicRecordNameStrategy() {
        SchemaRegistryClient registryClient = new MockSchemaRegistryClient();
        Map<String, Object> config = Map.of(
            "schema.registry.url", "mock://trip-scope",
            "value.subject.name.strategy", TopicRecordNameStrategy.class.getName(),
            "auto.register.schemas", true
        );

        try (KafkaAvroSerializer serializer = new KafkaAvroSerializer(registryClient, config);
            KafkaAvroDeserializer deserializer = new KafkaAvroDeserializer(registryClient, config)) {

            UUID eventId = UUID.randomUUID();
            GenericRecord original = buildTripRequested(eventId, Instant.now(), "VIP20");
            
            byte[] bytes = serializer.serialize("trip-events", original);
            Object decodedObj = deserializer.deserialize("trip-events", bytes);
            assertThat(decodedObj).isInstanceOf(GenericRecord.class);

            GenericRecord decoded = (GenericRecord) decodedObj;
            assertThat(decoded.get("eventId").toString()).isEqualTo(eventId.toString());
            assertThat(decoded.get("promoCode").toString()).isEqualTo("VIP20");
            assertThat((List<?>) decoded.get("waypoints")).hasSize(2);
        }
    }
}
