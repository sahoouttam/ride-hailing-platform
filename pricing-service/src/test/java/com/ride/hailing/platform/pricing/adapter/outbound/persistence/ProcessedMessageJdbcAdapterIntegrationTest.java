package com.ride.hailing.platform.pricing.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ProcessedMessageJdbcAdapter.class, ProcessedMessageJdbcAdapterIntegrationTest.FixedClockConfig.class})
@Testcontainers(disabledWithoutDocker = true)
class ProcessedMessageJdbcAdapterIntegrationTest {

    private static final Instant FIXED = Instant.parse("2026-12-28T10:00:00Z");

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(FIXED, ZoneOffset.UTC);
        }
    }

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private ProcessedMessageJdbcAdapter processedMessageJdbcAdapter;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void firstClaimSucceedsAndSecondIsRejected() {
        UUID messageId = UUID.randomUUID();

        assertThat(processedMessageJdbcAdapter.markProcessed(messageId)).isTrue();
        assertThat(processedMessageJdbcAdapter.markProcessed(messageId)).isFalse();
    }

    @Test
    void storesProcessedAtFromTheClock() {
        UUID messageId = UUID.randomUUID();

        processedMessageJdbcAdapter.markProcessed(messageId);

        OffsetDateTime stored = jdbcTemplate.queryForObject(
                "SELECT processed_at FROM processed_message WHERE message_id = ?",
                OffsetDateTime.class, messageId);
        assertThat(stored.toInstant()).isEqualTo(FIXED);
    }
}