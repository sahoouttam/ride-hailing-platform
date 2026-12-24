package com.ride.hailing.platform.trip.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({AvroSchemaCatalog.class, OutboxEventService.class,
         OutboxEventServiceIntegrationTest.FixedClockConfig.class})
public class OutboxEventServiceIntegrationTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-23T08:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OutboxEventService outboxEventService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AvroSchemaCatalog avroSchemaCatalog;

    @Autowired
    private TestEntityManager testEntityManager;

    private GenericRecord tripRequestedRecord(UUID eventId, String tripId) {
        Schema schema = avroSchemaCatalog.schemaFor("TripRequested");
        Schema waypointSchema = schema.getField("waypoints").schema().getElementType();
        Schema waypointTypeSchema = waypointSchema.getField("type").schema();

        GenericRecord pickup = new GenericData.Record(waypointSchema);
        pickup.put("lat", 12.9716);
        pickup.put("lng", 77.5946);
        pickup.put("sequence", 0);
        pickup.put("type", new GenericData.EnumSymbol(waypointTypeSchema, "PICKUP"));

        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", eventId.toString());
        record.put("occurredAt", FIXED_NOW.toEpochMilli());
        record.put("tripId", tripId);
        record.put("riderId", "rider-1");
        record.put("paymentMethodId", "pm-1");
        record.put("waypoints", List.of(pickup));
        return record;
    }

    @Test
    void save_happyPath_persistsAvroJsonInsideTransaction() {
        UUID id = UUID.randomUUID();
        GenericRecord genericRecord = tripRequestedRecord(id, "trip-1");

        OutboxEvent outboxEvent = outboxEventService.save(id, "trip-events", "trip-1", genericRecord);
        testEntityManager.flush();
        testEntityManager.clear();
        assertThat(outboxEvent).isNotNull();

        OutboxEvent reloaded = outboxEventRepository.findById(id).orElseThrow();
        assertThat(reloaded.getTopic()).isEqualTo("trip-events");
        assertThat(reloaded.getMessageKey()).isEqualTo("trip-1");
        assertThat(reloaded.getEventType()).isEqualTo("TripRequested");
        assertThat(reloaded.getCreatedAt()).isEqualTo(FIXED_NOW);
        assertThat(reloaded.getPublishedAt()).isNull();
        assertThat(reloaded.getFailedAt()).isNull();

        GenericRecord decoded = avroSchemaCatalog.fromAvroJson(
                reloaded.getEventType(), reloaded.getPayload());
        assertThat(decoded.get("eventId").toString()).isEqualTo(id.toString());
        assertThat(decoded.get("tripId").toString()).isEqualTo("trip-1");
    }

    @Test
    void saveIdMismatchThrowsIllegalArgumentExceptionAndDoesNotPersist() {
        UUID id = UUID.randomUUID();
        UUID differentEventId = UUID.randomUUID();
        GenericRecord genericRecord = tripRequestedRecord(differentEventId, "trip-2");

        assertThatThrownBy(() -> outboxEventService
                .save(id, "trip-events", "trip-2", genericRecord))
                .isInstanceOf(IllegalArgumentException.class);
        testEntityManager.flush();
        testEntityManager.clear();
        assertThat(outboxEventRepository.findById(id)).isEmpty();
        assertThat(outboxEventRepository.findById(differentEventId)).isEmpty();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void saveWithoutTransactionThrowsIllegalTransactionStateException() {
        UUID id = UUID.randomUUID();
        GenericRecord genericRecord = tripRequestedRecord(id, "trip-3");
        assertThatThrownBy(() -> outboxEventService
                    .save(id, "trip-events", "trip-3", genericRecord))
                    .isInstanceOf(IllegalTransactionStateException.class);
    }
}
