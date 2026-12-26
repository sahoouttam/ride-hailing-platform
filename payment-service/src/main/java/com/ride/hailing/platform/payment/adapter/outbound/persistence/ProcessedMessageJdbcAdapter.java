package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.payment.application.port.outbound.ProcessedMessagePort;

@Component
public class ProcessedMessageJdbcAdapter implements ProcessedMessagePort {

    private static final String INSERT_SQL = """
            INSERT INTO processed_message (message_id, processed_at)
            VALUES (?, ?)
            ON CONFLICT (message_id) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public ProcessedMessageJdbcAdapter(JdbcTemplate jdbcTemplate, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markProcessed(UUID messageId) {
        Objects.requireNonNull(messageId, "messageId must not be null");
        OffsetDateTime processedAt = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        int inserted = jdbcTemplate.update(INSERT_SQL, messageId, processedAt);
        return inserted == 1;
    }
    
}
