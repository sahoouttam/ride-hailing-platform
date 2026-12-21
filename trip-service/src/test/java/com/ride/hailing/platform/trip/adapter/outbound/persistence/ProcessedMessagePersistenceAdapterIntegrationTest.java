package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(ProcessedMessagePersistenceAdapter.class)
public class ProcessedMessagePersistenceAdapterIntegrationTest {
    
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private ProcessedMessagePersistenceAdapter processedMessagePersistenceAdapter;

    @Test
    void markProcessedReturnsTrueOnceAndFalseForDuplicateId() {
        UUID messageId = UUID.randomUUID();

        assertThat(processedMessagePersistenceAdapter.markProcessed(messageId)).isTrue();
        assertThat(processedMessagePersistenceAdapter.markProcessed(messageId)).isFalse();
    }

    @Test
    void markProcessedReturnsTrueForDifferentIds() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        assertThat(processedMessagePersistenceAdapter.markProcessed(first)).isTrue();
        assertThat(processedMessagePersistenceAdapter.markProcessed(second)).isTrue();
    }
}
