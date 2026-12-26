package com.ride.hailing.platform.payment.domain.event;

import java.time.Instant;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

public class PaymentCaptureFailed implements PaymentEvent {
    
    private final PaymentId paymentId;
    private final UUID tripId;
    private final UUID paymentMethodId;
    private final Money requestedAmount;
    private final String reason;
    private final Instant occurredAt;

    public PaymentCaptureFailed(PaymentId paymentId, UUID tripId, UUID paymentMethodId, 
                        Money requestedAmount, String reason, Instant occurredAt) {
        this.paymentId = paymentId;
        this.tripId = tripId;
        this.paymentMethodId = paymentMethodId;
        this.requestedAmount = requestedAmount;
        this.reason = reason;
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

    public Money getRequestedAmount() {
        return requestedAmount;
    }

    public String getReason() {
        return reason;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    
}
