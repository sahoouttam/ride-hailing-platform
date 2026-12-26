package com.ride.hailing.platform.payment.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.event.PaymentAuthorized;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptureFailed;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptured;
import com.ride.hailing.platform.payment.domain.event.PaymentDeclined;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;
import com.ride.hailing.platform.payment.domain.event.PaymentVoided;
import com.ride.hailing.platform.payment.domain.exception.CaptureExceedsAuthorizationException;
import com.ride.hailing.platform.payment.domain.exception.InvalidPaymentStateException;

public final class Payment {
    
    private static final long MAX_CAPTURE_NUMERATOR = 120L;
    private static final long MAX_CAPTURE_DENOMINATOR = 100L;

    private final PaymentId paymentId;
    private final UUID tripId;
    private final UUID paymentMethodId;
    private PaymentStatus paymentStatus;
    private final Money authorizedAmount;
    private Money capturedAmount;
    private String failureReason;
    private long version;
    private final Instant createdAt;
    private Instant updatedAt;

    private final List<PaymentEvent> domainEvents = new ArrayList<>();

    private Payment(PaymentId paymentId, UUID tripId, UUID paymentMethodId, 
            PaymentStatus paymentStatus, Money authorizedAmount, Money capturedAmount, 
            String failureReason, long version, Instant createdAt, Instant updatedAt) {
        this.paymentId = paymentId;
        this.tripId = tripId;
        this.paymentMethodId = paymentMethodId;
        this.paymentStatus = paymentStatus;
        this.authorizedAmount = authorizedAmount;
        this.capturedAmount = capturedAmount;
        this.failureReason = failureReason;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Payment authorize(UUID tripId, UUID paymentMethodId, Money amount, Instant now) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        requirePositive(amount, "amount");
        Objects.requireNonNull(now, "now must not be null");

        PaymentId paymentId = PaymentId.newId();
        Payment payment = new Payment(paymentId, tripId, paymentMethodId, PaymentStatus.AUTHORIZED, 
                amount, null, null, 0L, now, now);
        payment.domainEvents.add(new PaymentAuthorized(paymentId, tripId, 
                    paymentMethodId, amount, now));
        return payment;
    }

    public static Payment decline(UUID tripId, UUID paymentMethodId, Money amount, 
                                                                String reason, Instant now) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        requirePositive(amount, "amount");
        Objects.requireNonNull(now, "now must not be null");
        String normalizedReason = (reason == null || reason.isBlank()) ? "DECLINED" : reason;

        PaymentId paymentId = PaymentId.newId();
        Payment payment = new Payment(paymentId, tripId, paymentMethodId, PaymentStatus.FAILED, 
                amount, null, normalizedReason, 0L, now, now);
        payment.domainEvents.add(new PaymentDeclined(paymentId, tripId, paymentMethodId, amount, reason, now));
        return payment;
    }

    public static Payment rehydrate(PaymentId paymentId, UUID tripId, UUID paymentMethodId, 
                PaymentStatus paymentStatus, Money authorizedAmount, Money capturedAmount, 
                String failureReason, long version, Instant createdAt, Instant updatedAt) {
        return new Payment(paymentId, tripId, paymentMethodId, paymentStatus, authorizedAmount, 
            capturedAmount, failureReason, version, createdAt, updatedAt);
    }

    public void capture(Money amount, Instant now) {
        requirePositive(amount, "captureAmount");
        Objects.requireNonNull(now, "now must not be null");

        if (this.paymentStatus != PaymentStatus.AUTHORIZED) {
            throw new InvalidPaymentStateException(
                    "Cannot capture payment " + paymentId + " in state " + paymentStatus);
        }

        authorizedAmount.requireSameCurrency(amount);

        long lhs = Math.multiplyExact(amount.getMinorUnits(), MAX_CAPTURE_DENOMINATOR);
        long rhs = Math.multiplyExact(authorizedAmount.getMinorUnits(), MAX_CAPTURE_NUMERATOR);
        if (lhs > rhs) {
            throw new CaptureExceedsAuthorizationException(authorizedAmount, amount);
        }

        this.paymentStatus = PaymentStatus.CAPTURED;
        this.capturedAmount = amount;
        this.updatedAt = now;
        this.domainEvents.add(new PaymentCaptured(paymentId, tripId, amount, now));
    }

    public void voidAuthorization(Instant now) {
        Objects.requireNonNull(now, "now must not be null");

        if (this.paymentStatus != PaymentStatus.AUTHORIZED) {
            throw new InvalidPaymentStateException(
                    "Cannot void payment " + paymentId + " in state " + paymentStatus);
        }

        this.paymentStatus = PaymentStatus.VOIDED;
        this.updatedAt = now;
        this.domainEvents.add(new PaymentVoided(paymentId, tripId, now));
    }

    public void failCapture(Money requestedAmount, String reason, Instant now) {
        requirePositive(requestedAmount, "requestedAmount");
        Objects.requireNonNull(now, "now must not be null");

        if (!this.paymentStatus.canTransitionTo(PaymentStatus.FAILED)) {
            throw new InvalidPaymentStateException(
                    "Cannot fail capture for payment " + paymentId + " in state " + paymentStatus);
        }

        authorizedAmount.requireSameCurrency(requestedAmount);
        String normalizedReason = (reason == null || reason.isBlank()) ? "CAPTURE_FAILED" : reason;

        this.paymentStatus = PaymentStatus.FAILED;
        this.failureReason = normalizedReason;
        this.updatedAt = now;
        this.domainEvents.add(
                new PaymentCaptureFailed(paymentId, tripId, paymentMethodId, requestedAmount, normalizedReason, now)
        );
    }

    public List<PaymentEvent> pullDomainEvents() {
        List<PaymentEvent> events = List.copyOf(domainEvents);
        domainEvents.clear();
        return events; 
    }

    public static long getMaxCaptureNumerator() {
        return MAX_CAPTURE_NUMERATOR;
    }

    public static long getMaxCaptureDenominator() {
        return MAX_CAPTURE_DENOMINATOR;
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

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public Money getAuthorizedAmount() {
        return authorizedAmount;
    }

    public Money getCapturedAmount() {
        return capturedAmount;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<PaymentEvent> getDomainEvents() {
        return domainEvents;
    }

    private static void requirePositive(Money amount, String field) {
        Objects.requireNonNull(amount, field + " must not be null");
        if (amount.getMinorUnits() <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
    }
}
