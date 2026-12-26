package com.ride.hailing.platform.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

public final class PaymentAuthorized implements PaymentEvent {
    
    private final PaymentId paymentId;
    private final UUID tripId;
    private final UUID paymentMethodId;
    private final Money authorizedAmount;
    private final Instant occurredAt;

    public PaymentAuthorized(PaymentId paymentId, UUID tripId, UUID paymentMethodId, 
                                    Money authorizedAmount, Instant occurredAt) {
        this.paymentId = paymentId;
        this.tripId = tripId;
        this.paymentMethodId = paymentMethodId;
        this.authorizedAmount = authorizedAmount;
        this.occurredAt = occurredAt;
    }

    public PaymentId getPaymentId() {
        return paymentId;
    }

    public UUID getTripId() {
        return tripId;
    }

    public UUID getPaymentMethodId() {
        return paymentMethodId;
    }

    public Money getAuthorizedAmount() {
        return authorizedAmount;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    
}
