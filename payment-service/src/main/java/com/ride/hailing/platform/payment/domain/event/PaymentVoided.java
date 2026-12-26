package com.ride.hailing.platform.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.PaymentId;

public final class PaymentVoided implements PaymentEvent {
    
    private final PaymentId paymentId;
    private final UUID tripId;
    private final Instant occurredAt;


    public PaymentVoided(PaymentId paymentId, UUID tripId, Instant occurredAt) {
        this.paymentId = paymentId;
        this.tripId = tripId;
        this.occurredAt = occurredAt;
    }


    public PaymentId getPaymentId() {
        return paymentId;
    }


    public UUID getTripId() {
        return tripId;
    }


    public Instant getOccurredAt() {
        return occurredAt;
    }

    
}
