package com.ride.hailing.platform.trip.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import org.apache.avro.Schema;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
public class OutboxPublisherServiceIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private TestEntityManager testEntityManager;

    private final AvroSchemaCatalog schemaCatalog = new AvroSchemaCatalog();

    @SuppressWarnings("unchecked")
    private KafkaTemplate<String, GenericRecord> mockKafkaTemplate() {
        return mock(KafkaTemplate.class);
    }

    @SuppressWarnings("unchecked")
    private SendResult<String, GenericRecord> mockSendResult() {
        return mock(SendResult.class);
    }

    private KafkaTemplate<String, GenericRecord> kafkaTemplate() {
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, GenericRecord> template = mock(KafkaTemplate.class);
        return template;
    }

    private OutboxEvent persistTripRequested(UUID id, String key, String promoCode, Instant createdAt) {
        Schema schema = schemaCatalog.schemaFor("TripRequested");
        GenericRecord record = new GenericData.Record(schema);
        record.put("eventId", id.toString());
        record.put("occurredAt", createdAt.toEpochMilli());
        record.put("tripId", key);
        record.put("riderId", "rider-1");
        record.put("paymentMethodId", "pm-1");
        record.put("waypoints", List.of());
        record.put("promoCode", promoCode);

        OutboxEvent event = new OutboxEvent(
                id,
                "trip-events",
                key,
                "TripRequested",
                schemaCatalog.toAvroJson(record),
                createdAt
        );
        return testEntityManager.persistAndFlush(event);
    }

    @Test
    void publishPendingEmptyTableDoesNothingAndNeverTouchesKafka() {
        KafkaTemplate<String, GenericRecord> kafkaTemplate = kafkaTemplate();
        OutboxPublisherService publisherService = new OutboxPublisherService(
            outboxEventRepository, kafkaTemplate, 100, schemaCatalog
        );
        int publishedCount = publisherService.publishPending();

        assertThat(publishedCount).isZero();
        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void publishPendingThreeRowsSucceedPublishesInCreationOrder() {
        Instant base = Instant.parse("2026-12-21T06:00:00Z");
        OutboxEvent event1 = persistTripRequested(UUID.randomUUID(), "trip-10", null, base.plusSeconds(1));
        OutboxEvent event2 = persistTripRequested(UUID.randomUUID(), "trip-11", null, base.plusSeconds(2));
        OutboxEvent event3 = persistTripRequested(UUID.randomUUID(), "trip-12", null, base.plusSeconds(3));testEntityManager.clear();

        KafkaTemplate<String, GenericRecord> kafkaTemplate = mockKafkaTemplate();
        SendResult<String, GenericRecord> sendResult = mockSendResult();
        when(kafkaTemplate.send(anyString(), anyString(), any(GenericRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(sendResult));
        
        OutboxPublisherService publisherService = new OutboxPublisherService(
            outboxEventRepository, kafkaTemplate, 100, schemaCatalog);
        int publishedCount = publisherService.publishPending();
        testEntityManager.flush();
        testEntityManager.clear();

        ArgumentCaptor<GenericRecord> recordCaptor = ArgumentCaptor.forClass(GenericRecord.class);
        InOrder order = inOrder(kafkaTemplate);
        order.verify(kafkaTemplate).send(
            eq("trip-events"), eq("trip-10"), recordCaptor.capture());
        order.verify(kafkaTemplate).send(
            eq("trip-events"), eq("trip-11"), recordCaptor.capture());
        order.verify(kafkaTemplate).send(
            eq("trip-events"), eq("trip-12"), recordCaptor.capture());

        assertThat(publishedCount).isEqualTo(3);
        assertThat(recordCaptor.getAllValues())
                .extracting(r -> r.get("tripId").toString())
                .containsExactly("trip-10", "trip-11", "trip-12");

        assertThat(outboxEventRepository.findById(event1.getId())
                    .orElseThrow().getPublishedAt()).isNotNull();
        assertThat(outboxEventRepository.findById(event2.getId())
                    .orElseThrow().getPublishedAt()).isNotNull();
        assertThat(outboxEventRepository.findById(event3.getId())
                    .orElseThrow().getPublishedAt()).isNotNull();
    }

    @Test
    void publishPendingSecondSendFailsStopsAndLeavesSecondAndThirdUnpublished() {
        Instant base = Instant.parse("2026-12-21T06:10:00Z");
        OutboxEvent event1 = persistTripRequested(UUID.randomUUID(), "trip-10", null, base.plusSeconds(1));
        OutboxEvent event2 = persistTripRequested(UUID.randomUUID(), "trip-11", null, base.plusSeconds(2));
        OutboxEvent event3 = persistTripRequested(UUID.randomUUID(), "trip-12", null, base.plusSeconds(3));testEntityManager.clear();

        CompletableFuture<SendResult<String, GenericRecord>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("broker down"));

        KafkaTemplate<String, GenericRecord> kafkaTemplate = mockKafkaTemplate();
        SendResult<String, GenericRecord> sendResult = mockSendResult();
        when(kafkaTemplate.send(anyString(), anyString(), any(GenericRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(sendResult))
                .thenReturn(failedFuture)
                .thenReturn(CompletableFuture.completedFuture(sendResult));

        OutboxPublisherService publisherService = new OutboxPublisherService(
            outboxEventRepository, kafkaTemplate, 100, schemaCatalog);
        int publishedCount = publisherService.publishPending();
        testEntityManager.flush();
        testEntityManager.clear();

        assertThat(publishedCount).isEqualTo(1);
        assertThat(outboxEventRepository.findById(event1.getId())
                            .orElseThrow().getPublishedAt()).isNotNull();
        assertThat(outboxEventRepository.findById(event2.getId())
                            .orElseThrow().getPublishedAt()).isNull();
        assertThat(outboxEventRepository.findById(event3.getId())
                            .orElseThrow().getPublishedAt()).isNull();
    }

    @Test
    void publishPendingPoisonPillPayloadMarksFailedAndContinuesBatch() {
        Instant base = Instant.parse("2026-12-23T05:20:00Z");
        UUID badId = UUID.randomUUID();
        OutboxEvent badEvent = testEntityManager.persistAndFlush(new OutboxEvent(
            badId,
            "trip-events",
            "trip-bad",
            "TripRequested",
            "{not-valid-avro-json",
            base.plusSeconds(1)));
        OutboxEvent goodEvent = persistTripRequested(UUID.randomUUID(), "trip-good", "SAVE10", base.plusSeconds(2));
        testEntityManager.clear();

        KafkaTemplate<String, GenericRecord> kafkaTemplate = mockKafkaTemplate();
        when(kafkaTemplate.send(anyString(), anyString(), any(GenericRecord.class)))
            .thenReturn(CompletableFuture.completedFuture(mockSendResult()));

        OutboxPublisherService publisherService = new OutboxPublisherService(
            outboxEventRepository, kafkaTemplate, 100, schemaCatalog);

        int publishedCount = publisherService.publishPending();
        testEntityManager.flush();
        testEntityManager.clear();

        OutboxEvent reloadedBad = outboxEventRepository.findById(badEvent.getId()).orElseThrow();
        OutboxEvent reloadedGood = outboxEventRepository.findById(goodEvent.getId()).orElseThrow();

        assertThat(publishedCount).isEqualTo(1);
        assertThat(reloadedBad.getPublishedAt()).isNull();
        assertThat(reloadedBad.getFailedAt()).isNotNull();
        assertThat(reloadedBad.getFailureReason()).isNotBlank();
        assertThat(reloadedGood.getPublishedAt()).isNotNull();
        assertThat(reloadedGood.getFailedAt()).isNull();
    }
}
