package com.ride.hailing.platform.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

public final class PaymentCaptured implements PaymentEvent {
    
    private final PaymentId paymentId;
    private final UUID tripId;
    private final Money capturedAmount;
    private final Instant occurredAt;


    public PaymentCaptured(PaymentId paymentId, UUID tripId, Money capturedAmount, Instant occurredAt) {
        this.paymentId = paymentId;
        this.tripId = tripId;
        this.capturedAmount = capturedAmount;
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


    public Money getCapturedAmount() {
        return capturedAmount;
    }

}
