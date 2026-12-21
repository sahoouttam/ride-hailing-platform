package com.ride.hailing.platform.trip.adapter.outbound.persistence;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.ride.hailing.platform.trip.application.port.outbound.ProcessedMessagePort;

@Component
public class ProcessedMessagePersistenceAdapter implements ProcessedMessagePort {
    
    private final JdbcClient jdbcClient;

    public ProcessedMessagePersistenceAdapter(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean markProcessed(UUID messageId) {
        Objects.requireNonNull(messageId, "messageId must not be null");

        int inserted = jdbcClient.sql("""
                INSERT INTO processed_message (message_id, processed_at)
                VALUES (:messageId, :processedAt)
                ON CONFLICT (message_id) DO NOTHING
                """)
                .param("messageId", messageId)
                .param("processedAt", OffsetDateTime.now(ZoneOffset.UTC))
                .update();

        return inserted == 1;
    }

    
}
