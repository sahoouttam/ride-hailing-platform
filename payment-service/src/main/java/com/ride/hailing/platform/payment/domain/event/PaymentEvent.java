package com.ride.hailing.platform.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.PaymentId;

public interface PaymentEvent {
    PaymentId getPaymentId();

    UUID getTripId();

    Instant getOccurredAt();
}