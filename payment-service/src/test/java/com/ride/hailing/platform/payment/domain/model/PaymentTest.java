package com.ride.hailing.platform.payment.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.payment.domain.event.PaymentAuthorized;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptureFailed;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptured;
import com.ride.hailing.platform.payment.domain.event.PaymentDeclined;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;
import com.ride.hailing.platform.payment.domain.event.PaymentVoided;
import com.ride.hailing.platform.payment.domain.exception.CaptureExceedsAuthorizationException;
import com.ride.hailing.platform.payment.domain.exception.InvalidPaymentStateException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class PaymentTest {
    
    private static final Instant T0 = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-25T10:05:00Z");

    @Test
    void authorizeAndCaptureWithinTolerance() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money authAmount = Money.ofMinor(25_000L, "USD"); 
        Money captureAmount = Money.ofMinor(27_500L, "USD");

        Payment payment = Payment.authorize(tripId, paymentMethodId, authAmount, T0);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        List<PaymentEvent> authEvents = payment.pullDomainEvents();
        assertThat(authEvents).hasSize(1);
        assertThat(authEvents.get(0)).isInstanceOf(PaymentAuthorized.class);

        payment.capture(captureAmount, T1);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.CAPTURED);
        List<PaymentEvent> captureEvents = payment.pullDomainEvents();
        assertThat(captureEvents).hasSize(1);
        assertThat(captureEvents.get(0)).isInstanceOf(PaymentCaptured.class);
    }

    @Test
    void captureAbove120PercentThrows() {
        Payment payment = Payment.authorize(
            UUID.randomUUID(), UUID.randomUUID(),
            Money.ofMinor(25_000L, "USD"), T0);

        payment.pullDomainEvents();
        Money overLimit = Money.ofMinor(30_001L, "USD");
        assertThatThrownBy(() -> payment.capture(overLimit, T0))
                .isInstanceOf(CaptureExceedsAuthorizationException.class);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    }

    @Test
    void captureOrVoidAfterTerminalStateThrows() {
        Money amount = Money.ofMinor(10_000L, "USD");
        Payment captured = Payment.authorize(UUID.randomUUID(), UUID.randomUUID(), amount, T0);

        captured.capture(amount, T1);
        assertThatThrownBy(() -> captured.capture(amount, T1))
                .isInstanceOf(InvalidPaymentStateException.class);
        assertThatThrownBy(() -> captured.voidAuthorization(T1))
                .isInstanceOf(InvalidPaymentStateException.class);

        Payment voided = Payment.authorize(UUID.randomUUID(), UUID.randomUUID(), amount, T0);
        voided.pullDomainEvents();
        voided.voidAuthorization(T1);
        List<PaymentEvent> voidEvents = voided.pullDomainEvents();
        assertThat(voidEvents).hasSize(1);
        assertThat(voidEvents.get(0)).isInstanceOf(PaymentVoided.class);
        assertThatThrownBy(() -> voided.capture(amount, T1))
                .isInstanceOf(InvalidPaymentStateException.class);
        assertThatThrownBy(() -> voided.voidAuthorization(T1))
                .isInstanceOf(InvalidPaymentStateException.class);
    }

    @Test
    void declineCreatesFailedPayment() {
        Money amount = Money.ofMinor(15_000L, "USD");
        Payment declined = Payment.decline(UUID.randomUUID(), UUID.randomUUID(), 
                            amount, "CARD_DECLINED", T0);
        assertThat(declined.getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(declined.getFailureReason()).isEqualTo("CARD_DECLINED");
        assertThatThrownBy(() -> declined.capture(amount, T1))
                .isInstanceOf(InvalidPaymentStateException.class);
        assertThatThrownBy(() -> declined.voidAuthorization(T1))
                .isInstanceOf(InvalidPaymentStateException.class);

        List<PaymentEvent> events = declined.pullDomainEvents();
        assertThat(events).hasSize(1);
        assertThat(events.get(0)).isInstanceOf(PaymentDeclined.class);
    }

    @Test
    void captureAtExact120PercentSucceeds() {
        Payment payment = Payment.authorize(
                UUID.randomUUID(), UUID.randomUUID(),
                Money.ofMinor(25_000L, "USD"),
                T0
        );
        payment.pullDomainEvents();

        Money exactLimit = Money.ofMinor(30_000L, "USD");
        payment.capture(exactLimit, T1);

        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(payment.getCapturedAmount()).isEqualTo(exactLimit);
    }

    @Test
    void authorizeWithZeroAmountThrows() {
        assertThatThrownBy(() -> Payment.authorize(UUID.randomUUID(),UUID.randomUUID(),
                        Money.ofMinor(0L, "USD"),T0))
                .isInstanceOf(IllegalArgumentException.class);
        
    }

    @Test
    void failCaptureTransitionsToFailedAndBlocksSubsequentCaptureOrVoid() {
        UUID tripId = UUID.randomUUID();
        UUID pmId = UUID.randomUUID();
        Money authAmount = Money.ofMinor(25_000L, "USD");
        Money requestedCapture = Money.ofMinor(35_000L, "USD");

        Payment payment = Payment.authorize(tripId, pmId, authAmount, T0);
        payment.pullDomainEvents();

        payment.failCapture(requestedCapture, "EXCEEDS_TOLERANCE", T1);

        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getFailureReason()).isEqualTo("EXCEEDS_TOLERANCE");

        List<PaymentEvent> events = payment.pullDomainEvents();
        assertEquals(1, events.size());
        PaymentCaptureFailed failedEvent = assertInstanceOf(PaymentCaptureFailed.class, events.get(0));
        assertEquals(requestedCapture, failedEvent.getRequestedAmount());
        assertEquals("EXCEEDS_TOLERANCE", failedEvent.getReason());

        assertThrows(InvalidPaymentStateException.class,
                () -> payment.capture(Money.ofMinor(25_000L, "USD"), T1));
        assertThrows(InvalidPaymentStateException.class,
                () -> payment.voidAuthorization(T1));
    }
}
