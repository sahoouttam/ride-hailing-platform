package com.ride.hailing.platform.trip.infrastructure.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Import(OutboxEventService.class)
@Testcontainers
public class OutboxEventServiceIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private OutboxEventService outboxEventService;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestEntityManager testEntityManager;

    @Test
    void savePersistsEnvelopeJsonWithNullPublishedAt() throws Exception {
        UUID tripId = UUID.randomUUID();
        Map<String, Object> payload = Map.of(
            "tripId", tripId.toString(), 
            "currency", "INR");

        outboxEventService.save("trip.events", tripId.toString(), "TripRequested", payload);
        testEntityManager.flush();
        testEntityManager.clear();

        List<OutboxEvent> outboxEvents = outboxEventRepository.findAll();
        assertThat(outboxEvents).hasSize(1);


        OutboxEvent outboxEvent = outboxEvents.get(0);
        assertThat(outboxEvent.getTopic()).isEqualTo("trip.events");
        assertThat(outboxEvent.getMessageKey()).isEqualTo(tripId.toString());
        assertThat(outboxEvent.getEventType()).isEqualTo("TripRequested");
        assertThat(outboxEvent.getPublishedAt()).isNull();

        JsonNode json = objectMapper.readTree(outboxEvent.getPayload());
        assertThat(json.path("eventId").asText()).isEqualTo(outboxEvent.getId().toString());
        assertThat(json.path("eventType").asText()).isEqualTo("TripRequested");
        assertThat(json.path("aggregateId").asText()).isEqualTo(tripId.toString());
        assertThat(json.path("payload").path("currency").asText()).isEqualTo("INR");
    }

    @Test
    @Transactional(propagation = Propagation.NEVER)
    void saveWithoutActiveTransactionThrowsIllegalTransactionStateException() {
        assertThatThrownBy(() -> outboxEventService.save(
                        "trip.events", 
                        UUID.randomUUID().toString(), 
                        "TripRequested", 
                        Map.of("status", "REQUESTED")
                    )).isInstanceOf(IllegalTransactionStateException.class);
    }
}
