package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers(disabledWithoutDocker = true)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
    ProcessedMessageJdbcAdapter.class,
    ProcessedMessageJdbcAdapterIntegrationTest.TestClockConfig.class
})
public class ProcessedMessageJdbcAdapterIntegrationTest {
    
    @TestConfiguration
    static class TestClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-26T15:44:00Z"), ZoneOffset.UTC);
        }
    }

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("payment_db")
            .withUsername("payment_user")
            .withPassword("payment_pass");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private ProcessedMessageJdbcAdapter adapter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void markProcessedReturnsTrueFirstTimeAndFalseOnDuplicate() {
        UUID messageId = UUID.randomUUID();

        boolean first = adapter.markProcessed(messageId);
        boolean second = adapter.markProcessed(messageId);

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM processed_message WHERE message_id = ?",
                Integer.class, messageId);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void markProcessedStoresProcessedAtFromClock() {
        UUID messageId = UUID.randomUUID();

        adapter.markProcessed(messageId);

        OffsetDateTime processedAt = jdbcTemplate.queryForObject(
                "SELECT processed_at FROM processed_message WHERE message_id = ?",
                OffsetDateTime.class, messageId);
        assertThat(processedAt.toInstant()).isEqualTo(Instant.parse("2026-12-26T15:44:00Z"));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void markProcessedOutsideTransactionIsRejected() {
        assertThatThrownBy(() -> adapter.markProcessed(UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
