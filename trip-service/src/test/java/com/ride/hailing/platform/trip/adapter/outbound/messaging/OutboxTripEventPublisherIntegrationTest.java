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

import com.ride.hailing.platform.trip.domain.event.TripDriverReserved;
import com.ride.hailing.platform.trip.domain.event.TripPaymentAuthorized;
import com.ride.hailing.platform.trip.domain.model.TripId;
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
        OutboxTripEventPublisher.class,
        TripEventAvroMapper.class,
        OutboxEventService.class,
        AvroSchemaCatalog.class,
        OutboxTripEventPublisherIntegrationTest.FixedClockConfig.class
})
public class OutboxTripEventPublisherIntegrationTest {
    
    private static final Instant FIXED_NOW = Instant.parse("2026-12-23T12:00:00Z");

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
    private OutboxTripEventPublisher tripEventPublisher;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AvroSchemaCatalog avroSchemaCatalog;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void publishTwoEventsForSameTripPersistsInOrderWithDecodablePayloads() {
        TripId tripId = new TripId(UUID.randomUUID());
        TripPaymentAuthorized paymentAuthorized = new TripPaymentAuthorized(
            tripId, FIXED_NOW, UUID.randomUUID());
        TripDriverReserved driverReserved = new TripDriverReserved(
            tripId, FIXED_NOW, UUID.randomUUID());
        tripEventPublisher.publish(List.of(paymentAuthorized, driverReserved));
        testEntityManager.flush();
        testEntityManager.clear();

        List<OutboxEvent> outboxEvents = outboxEventRepository
            .findByPublishedAtIsNullAndFailedAtIsNullOrderBySequenceNoAsc(PageRequest.of(0, 10));
        assertThat(outboxEvents).hasSize(2);
        assertThat(outboxEvents).allSatisfy(event -> {
            assertThat(event.getTopic()).isEqualTo(KafkaTopics.TOPIC_TRIP_EVENTS);
            assertThat(event.getMessageKey()).isEqualTo(tripId.value().toString());
            assertThat(event.getSequenceNo()).isNotNull();
        });

        OutboxEvent outboxEvent1 = outboxEvents.get(0);
        OutboxEvent outboxEvent2 = outboxEvents.get(1);
        assertThat(outboxEvent1.getEventType()).isEqualTo("TripPaymentAuthorized");
        assertThat(outboxEvent2.getEventType()).isEqualTo("TripDriverReserved");
        assertThat(outboxEvent1.getSequenceNo()).isLessThan(outboxEvent2.getSequenceNo());

        GenericRecord record1 = avroSchemaCatalog.fromAvroJson(
            outboxEvent1.getEventType(), outboxEvent1.getPayload());
        GenericRecord record2 = avroSchemaCatalog.fromAvroJson(
            outboxEvent2.getEventType(), outboxEvent2.getPayload());
        assertThat(record1.get("tripId").toString()).isEqualTo(tripId.value().toString());
        assertThat(record2.get("tripId").toString()).isEqualTo(tripId.value().toString());
    }

    @Test
    void relayQueryTiedCreatedAtReturnsRowsInInsertOrderViaSequenceNo() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        OutboxEvent first = new OutboxEvent(firstId, KafkaTopics.TOPIC_TRIP_EVENTS, 
            "trip-tie", "TripPaymentAuthorized", "{}", FIXED_NOW);
        OutboxEvent second = new OutboxEvent(secondId, KafkaTopics.TOPIC_TRIP_EVENTS, 
            "trip-tie", "TripDriverReserved", "{}", FIXED_NOW);

        outboxEventRepository.saveAndFlush(first);
        outboxEventRepository.saveAndFlush(second);
        testEntityManager.clear();

        List<OutboxEvent> outboxEvents = outboxEventRepository
            .findByPublishedAtIsNullAndFailedAtIsNullOrderBySequenceNoAsc(PageRequest.of(0, 10));
        assertThat(outboxEvents).extracting(OutboxEvent::getId).containsExactly(firstId, secondId);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void publishWithoutTransactionThrowsIllegalTransactionStateException() {
        TripId tripId = new TripId(UUID.randomUUID());
        TripDriverReserved driverReserved = new TripDriverReserved(tripId, FIXED_NOW, UUID.randomUUID());

        assertThatThrownBy(() -> tripEventPublisher.publish(List.of(driverReserved)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
