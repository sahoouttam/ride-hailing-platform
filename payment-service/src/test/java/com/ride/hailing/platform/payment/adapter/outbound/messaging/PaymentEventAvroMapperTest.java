package com.ride.hailing.platform.payment.adapter.outbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.avro.generic.GenericRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.payment.domain.event.PaymentAuthorized;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptured;
import com.ride.hailing.platform.payment.domain.event.PaymentDeclined;
import com.ride.hailing.platform.payment.domain.event.PaymentVoided;
import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.PaymentId;
import com.ride.hailing.platform.payment.infrastructure.outbox.AvroSchemaCatalog;

public class PaymentEventAvroMapperTest {
    
    private AvroSchemaCatalog schemaCatalog;
    private PaymentEventAvroMapper eventAvroMapper;

    @BeforeEach
    void setUp() {
        schemaCatalog = new AvroSchemaCatalog();
        eventAvroMapper = new PaymentEventAvroMapper(schemaCatalog);
    }

    @Test
    void mapsPaymentAuthorizedToGenericRecord() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID authorizationId = UUID.randomUUID();
        Money amount = Money.ofMinor(2500L, "INR");
        Instant occurredAt = Instant.parse("2026-12-27T10:00:00Z");

        PaymentAuthorized paymentAuthorized = new PaymentAuthorized(
            PaymentId.of(paymentId), tripId, authorizationId, amount, occurredAt);
        
        Optional<GenericRecord> recordOpt = eventAvroMapper.toRecord(eventId, paymentAuthorized);

        assertThat(recordOpt).isPresent();
        GenericRecord record = recordOpt.get();
        assertThat(record.get("eventId").toString()).isEqualTo(eventId.toString());
        assertThat(record.get("tripId").toString()).isEqualTo(tripId.toString());
        assertThat(record.get("authorizationId").toString()).isEqualTo(paymentId.toString());
        assertThat(record.get("occurredAt")).isEqualTo(occurredAt.toEpochMilli());
    }

    @Test
    void mapsPaymentCapturedToGenericRecord() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        Money capturedAmount = Money.ofMinor(4200L, "INR");
        Instant occurredAt = Instant.parse("2026-12-27T10:00:00Z");

        PaymentCaptured paymentCaptured = new PaymentCaptured(
            PaymentId.of(paymentId), tripId, capturedAmount, occurredAt);
        
        Optional<GenericRecord> recordOpt = eventAvroMapper.toRecord(eventId, paymentCaptured);

        assertThat(recordOpt).isPresent();
        GenericRecord record = recordOpt.get();
        assertThat(record.get("eventId").toString()).isEqualTo(eventId.toString());
        assertThat(record.get("capturedAmountMinor")).isEqualTo(4200L);
        assertThat(record.get("currency").toString()).isEqualTo("INR");
        assertThat(record.get("occurredAt")).isEqualTo(occurredAt.toEpochMilli());
    }

    @Test
    void mapsPaymentFailedToGenericRecord() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(2500L, "INR");
        Instant occurredAt = Instant.parse("2026-12-27T10:10:00Z");

        PaymentDeclined paymentDeclined = new PaymentDeclined(PaymentId.of(paymentId), tripId, 
                paymentMethodId, amount, "INSUFFICIENT_FUNDS", occurredAt);

        Optional<GenericRecord> recordOpt = eventAvroMapper.toRecord(eventId, paymentDeclined);

        assertThat(recordOpt).isPresent();
        GenericRecord record = recordOpt.get();
        assertThat(record.get("eventId").toString()).isEqualTo(eventId.toString());
        assertThat(record.get("tripId").toString()).isEqualTo(tripId.toString());
        assertThat(record.get("reason").toString()).isEqualTo("INSUFFICIENT_FUNDS");
        assertThat(record.get("occurredAt")).isEqualTo(occurredAt.toEpochMilli());
    }

    @Test
    void paymentVoidedReturnsEmptyOptional() {
        UUID eventId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-12-27T10:10:00Z");
        PaymentVoided paymentVoided = new PaymentVoided(
            PaymentId.of(paymentId), tripId, occurredAt);
        assertThat(eventAvroMapper.toRecord(eventId, paymentVoided)).isEmpty();
    }
}