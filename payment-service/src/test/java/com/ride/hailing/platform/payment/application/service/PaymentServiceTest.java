package com.ride.hailing.platform.payment.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ride.hailing.platform.payment.application.fake.FakeLedgerRepository;
import com.ride.hailing.platform.payment.application.fake.FakePaymentEventPublisher;
import com.ride.hailing.platform.payment.application.fake.FakePaymentGateway;
import com.ride.hailing.platform.payment.application.fake.FakePaymentRepository;
import com.ride.hailing.platform.payment.application.fake.FakeProcessedMessagePort;
import com.ride.hailing.platform.payment.domain.event.PaymentAuthorized;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptureFailed;
import com.ride.hailing.platform.payment.domain.event.PaymentCaptured;
import com.ride.hailing.platform.payment.domain.event.PaymentDeclined;
import com.ride.hailing.platform.payment.domain.event.PaymentVoided;
import com.ride.hailing.platform.payment.domain.exception.InvalidPaymentStateException;
import com.ride.hailing.platform.payment.domain.exception.PaymentNotFoundException;
import com.ride.hailing.platform.payment.domain.model.EntryType;
import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;
import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class PaymentServiceTest {
    
    private static final Instant FIXED_TIME = Instant.parse("2026-06-01T10:00:00Z");

    private FakePaymentRepository paymentRepository;
    private FakeLedgerRepository ledgerRepository;
    private FakePaymentEventPublisher paymentEventPublisher;
    private FakePaymentGateway paymentGateway;
    private FakeProcessedMessagePort processedMessages;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentRepository = new FakePaymentRepository();
        ledgerRepository = new FakeLedgerRepository();
        paymentEventPublisher = new FakePaymentEventPublisher();
        paymentGateway = new FakePaymentGateway();
        processedMessages = new FakeProcessedMessagePort();
        Clock clock = Clock.fixed(FIXED_TIME, ZoneOffset.UTC);
        paymentService = new PaymentService(paymentRepository, ledgerRepository, 
            paymentEventPublisher, paymentGateway, processedMessages, clock);
    }

    @Test
    void authorizeApprovedCreatesAuthorizedPaymentAndPublishesEvent() {
        UUID messageId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(25_000L, "USD");
        paymentService.authorize(messageId, tripId, paymentMethodId, amount);

        Payment payment = paymentService.getByTripId(tripId);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
        assertThat(paymentRepository.saveCount()).isEqualTo(1);

        assertThat(paymentGateway.calls()).hasSize(1);
        FakePaymentGateway.AuthorizationCall call = paymentGateway.calls().get(0);
        assertThat(call.idempotencyKey()).isEqualTo(tripId);
        assertThat(call.paymentMethodId()).isEqualTo(paymentMethodId);
        assertThat(call.amount()).isEqualTo(amount);

        List<PaymentAuthorized> events = paymentEventPublisher.eventsOfType(PaymentAuthorized.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getTripId()).isEqualTo(tripId);
    }

    @Test
    void authorizeDeclinedCreatesFailedPaymentAndPublishesDeclinedEvent() {
        UUID messageId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(15_000L, "USD");
        paymentGateway.declineFor(paymentMethodId, "INSUFFICIENT_FUNDS");

        paymentService.authorize(messageId, tripId, paymentMethodId, amount);
        Payment payment = paymentService.getByTripId(tripId);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);

        List<PaymentDeclined> events = paymentEventPublisher.eventsOfType(PaymentDeclined.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getReason()).isEqualTo("INSUFFICIENT_FUNDS");
    }

    @Test
    void duplicateMessageIdIsSkippedWithoutSecondGatewayCall() {
        UUID messageId = UUID.randomUUID();
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(messageId, tripId, paymentMethodId, amount);
        paymentService.authorize(messageId, tripId, paymentMethodId, amount);

        assertThat(paymentRepository.saveCount()).isEqualTo(1);
        assertThat(paymentGateway.calls()).hasSize(1);
        assertThat(paymentEventPublisher.eventsOfType(PaymentAuthorized.class)).hasSize(1);
    }

    @Test
    void secondAuthorizeForSameTripWithNewMessageIdIsNoOp() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);
        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);

        assertThat(paymentRepository.saveCount()).isEqualTo(1);
        assertThat(paymentGateway.calls()).hasSize(1);
        assertThat(paymentEventPublisher.eventsOfType(PaymentAuthorized.class)).hasSize(1);
    }

    @Test
    void captureWithinTolerancePostsLedgerAndPublishesCapturedEvent() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money authAmount = Money.ofMinor(25_000L, "USD");
        Money captureAmount = Money.ofMinor(30_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, authAmount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();
        paymentEventPublisher.clear();

        paymentService.capture(UUID.randomUUID(), tripId, authorizationId, captureAmount);

        Payment payment = paymentService.getByTripId(tripId);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.CAPTURED);

        List<LedgerTransaction> transactions = ledgerRepository.savedTransactions();
        assertThat(transactions).hasSize(1);
        LedgerTransaction transaction = transactions.get(0);
        long debits = transaction.getLedgerEntries().stream()
                .filter(ledgerEntry -> ledgerEntry.getEntryType() == EntryType.DEBIT)
                .mapToLong(ledgerEntry -> ledgerEntry.getAmount().getMinorUnits())
                .reduce(0L, Long::sum);
        long credits = transaction.getLedgerEntries().stream()
                .filter(ledgerEntry -> ledgerEntry.getEntryType() == EntryType.CREDIT)
                .mapToLong(ledgerEntry -> ledgerEntry.getAmount().getMinorUnits())
                .reduce(0L, Long::sum);
        assertThat(debits).isEqualTo(credits);

        List<PaymentCaptured> events = paymentEventPublisher.eventsOfType(PaymentCaptured.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getCapturedAmount()).isEqualTo(captureAmount);
    }

    @Test
    void captureAboveToleranceFailsPaymentWithoutLedgerEntry() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money authAmount = Money.ofMinor(25_000L, "USD");
        Money excessiveCapture = Money.ofMinor(30_001L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, authAmount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();
        paymentEventPublisher.clear();

        paymentService.capture(UUID.randomUUID(), tripId, authorizationId, excessiveCapture);

        Payment payment = paymentService.getByTripId(tripId);
        assertThat(payment.getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(ledgerRepository.savedTransactions()).isEmpty();

        List<PaymentCaptureFailed> events = paymentEventPublisher.eventsOfType(PaymentCaptureFailed.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getRequestedAmount()).isEqualTo(excessiveCapture);
    }

    @Test
    void captureWithWrongTripIdOrUnknownAuthorizationThrowsNotFound() {
        UUID tripId = UUID.randomUUID();
        UUID wrongTripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();

        assertThatThrownBy(() -> paymentService.capture(UUID.randomUUID(), wrongTripId, 
                                authorizationId, amount))
                        .isInstanceOf(PaymentNotFoundException.class);
        assertThatThrownBy(() -> paymentService.capture(UUID.randomUUID(), tripId, 
                                UUID.randomUUID(), amount))
                        .isInstanceOf(PaymentNotFoundException.class);
    }

    @Test
    void voidAuthorizedTransitionsToVoidedAndPublishesEvent() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();
        paymentEventPublisher.clear();

        paymentService.voidAuthorization(UUID.randomUUID(), tripId, authorizationId);
        assertThat(paymentService.getByTripId(tripId).getPaymentStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(paymentEventPublisher.eventsOfType(PaymentVoided.class)).hasSize(1);
    }

    @Test
    void voidTwiceAndVoidFailedPaymentAreNoOps() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();
        paymentEventPublisher.clear();

        paymentService.voidAuthorization(UUID.randomUUID(), tripId, authorizationId);
        paymentService.voidAuthorization(UUID.randomUUID(), tripId, authorizationId);
        assertThat(paymentEventPublisher.all()).hasSize(1);

        UUID failedTripId = UUID.randomUUID();
        paymentGateway.declineFor(paymentMethodId, "DECLINED");
        paymentService.authorize(UUID.randomUUID(), failedTripId, paymentMethodId, amount);
        UUID failedAuthId = paymentService.getByTripId(failedTripId).getPaymentId().value();
        int eventsBeforeFailedVoid = paymentEventPublisher.all().size();

        paymentService.voidAuthorization(UUID.randomUUID(), failedTripId, failedAuthId);
        assertThat(paymentService.getByTripId(failedTripId).getPaymentStatus())
                .isEqualTo(PaymentStatus.FAILED);
        assertThat(paymentEventPublisher.all()).hasSize(eventsBeforeFailedVoid);
    }

    @Test
    void captureAfterVoidThrowsInvalidPaymentState() {
        UUID tripId = UUID.randomUUID();
        UUID paymentMethodId = UUID.randomUUID();
        Money amount = Money.ofMinor(10_000L, "USD");

        paymentService.authorize(UUID.randomUUID(), tripId, paymentMethodId, amount);
        UUID authorizationId = paymentService.getByTripId(tripId).getPaymentId().value();

        paymentService.voidAuthorization(UUID.randomUUID(), tripId, authorizationId);

        assertThat(paymentService.getByTripId(tripId)).isNotNull();
        assertThatThrownBy(() -> paymentService.capture(paymentMethodId, tripId, 
                            authorizationId, amount))
                .isInstanceOf(InvalidPaymentStateException.class);
    }
}

