package com.ride.hailing.platform.trip.adapter.outbound.messaging;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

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
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.ride.hailing.platform.trip.domain.model.Location;
import com.ride.hailing.platform.trip.domain.model.Money;
import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.Waypoint;
import com.ride.hailing.platform.trip.domain.model.WaypointType;
import com.ride.hailing.platform.trip.infrastructure.config.KafkaTopics;
import com.ride.hailing.platform.trip.infrastructure.outbox.AvroSchemaCatalog;
import com.ride.hailing.platform.trip.infrastructure.outbox.OutboxEvent;
import com.ride.hailing.platform.trip.infrastructure.outbox.OutboxEventRepository;
import com.ride.hailing.platform.trip.infrastructure.outbox.OutboxEventService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import({
        OutboxSagaCommandPublisher.class,
        OutboxEventService.class,
        AvroSchemaCatalog.class,
        OutboxSagaCommandPublisherIntegrationTest.FixedClockConfig.class
})
public class OutboxSagaCommandPublisherIntegrationTest {
    
    private static final Instant FIXED_NOW = Instant.parse("2026-12-24T05:00:00Z");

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
    private OutboxSagaCommandPublisher sagaCommandPublisher;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AvroSchemaCatalog avroSchemaCatalog;

    @Autowired
    private TestEntityManager testEntityManager;

    private OutboxEvent latestRow() {
        testEntityManager.flush();
        testEntityManager.clear();
        List<OutboxEvent> rows = outboxEventRepository
                .findByPublishedAtIsNullAndFailedAtIsNullOrderBySequenceNoAsc(PageRequest.of(0, 50));
        return rows.get(rows.size() - 1);
    }

    @Test
    void authorizePaymentPersistsCommandAndDecodesPayload() {
        TripId tripId = new TripId(UUID.randomUUID());
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.of("31.75", "INR");

        sagaCommandPublisher.authorizePayment(tripId, paymentMethodId, amount);
        OutboxEvent outboxEvent = latestRow();

        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopics.TOPIC_PAYMENT_COMMANDS);
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.value().toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("AuthorizePayment");

        GenericRecord record = avroSchemaCatalog.fromAvroJson(
            outboxEvent.getEventType(), outboxEvent.getPayload());
        assertThat(record.get("commandId").toString()).isEqualTo(outboxEvent.getId().toString());
        assertThat(record.get("amountMinor")).isEqualTo(3175L);
        assertThat(record.get("currency").toString()).isEqualTo("INR");
    }

    @Test
    void capturePaymentPersistsCommandAndDecodesPayload() {
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();
        Money amount = Money.of("31.75", "INR");

        sagaCommandPublisher.capturePayment(tripId, authId, amount);
        OutboxEvent outboxEvent = latestRow();

        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopics.TOPIC_PAYMENT_COMMANDS);
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.value().toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("CapturePayment");

        GenericRecord record = avroSchemaCatalog.fromAvroJson(
            outboxEvent.getEventType(), outboxEvent.getPayload());
        assertThat(record.get("commandId").toString()).isEqualTo(outboxEvent.getId().toString());
        assertThat(record.get("authorizationId").toString()).isEqualTo(authId.toString());
        assertThat(record.get("amountMinor")).isEqualTo(3175L);
        assertThat(record.get("currency").toString()).isEqualTo("INR");
    }

    @Test
    void voidAuthorizationPersistsCommandAndDecodesPayload() {
        TripId tripId = new TripId(UUID.randomUUID());
        UUID authId = UUID.randomUUID();

        sagaCommandPublisher.voidAuthorization(tripId, authId);
        OutboxEvent outboxEvent = latestRow();

        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopics.TOPIC_PAYMENT_COMMANDS);
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.value().toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("VoidAuthorization");

        GenericRecord record = avroSchemaCatalog.fromAvroJson(
            outboxEvent.getEventType(), outboxEvent.getPayload());
        assertThat(record.get("commandId").toString()).isEqualTo(outboxEvent.getId().toString());
        assertThat(record.get("authorizationId").toString()).isEqualTo(authId.toString());
        assertThat(record.get("reason")).isNotNull();
    }

    @Test
    void requestMatchPersistsCommandWithWaypointsAndDecodesPayload() {
        TripId tripId = new TripId(UUID.randomUUID());
        List<Waypoint> waypoints = List.of(
                new Waypoint(0, WaypointType.PICKUP, new Location(12.9716, 77.5946)),
                new Waypoint(1, WaypointType.DROPOFF, new Location(12.9352, 77.6245))
        );

        sagaCommandPublisher.requestMatch(tripId, waypoints);
        OutboxEvent outboxEvent = latestRow();

        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopics.TOPIC_MATCH_COMMANDS);
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.value().toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("RequestDriverMatch");

        GenericRecord record = avroSchemaCatalog.fromAvroJson(
            outboxEvent.getEventType(), outboxEvent.getPayload());
        assertThat(record.get("commandId").toString()).isEqualTo(outboxEvent.getId().toString());
        
        @SuppressWarnings("unchecked")
        List<GenericRecord> recordWaypoints = (List<GenericRecord>) record.get("waypoints");
        assertThat(recordWaypoints).hasSize(2);
        assertThat(recordWaypoints.get(0).get("sequence")).isEqualTo(0);
        assertThat(recordWaypoints.get(0).get("type").toString()).isEqualTo("PICKUP");
        assertThat(recordWaypoints.get(1).get("sequence")).isEqualTo(1);
        assertThat(recordWaypoints.get(1).get("type").toString()).isEqualTo("DROPOFF");
    }

    @Test
    void releaseReservationPersistsCommandAndDecodesPayload() {
        TripId tripId = new TripId(UUID.randomUUID());
        UUID driverId = UUID.randomUUID();

        sagaCommandPublisher.releaseReservation(tripId, driverId);
        OutboxEvent outboxEvent = latestRow();

        assertThat(outboxEvent.getTopic()).isEqualTo(KafkaTopics.TOPIC_MATCH_COMMANDS);
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.value().toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("ReleaseReservation");

        GenericRecord record = avroSchemaCatalog.fromAvroJson(
            outboxEvent.getEventType(), outboxEvent.getPayload());
        assertThat(record.get("commandId").toString()).isEqualTo(outboxEvent.getId().toString());
        assertThat(record.get("driverId").toString()).isEqualTo(driverId.toString());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void publishCommandWithoutTransaction_throwsIllegalTransactionStateException() {
        TripId tripId = new TripId(UUID.randomUUID());

        assertThatThrownBy(() -> sagaCommandPublisher.voidAuthorization(tripId, UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
