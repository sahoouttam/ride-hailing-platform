package com.ride.hailing.platform.payment.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.payment.application.port.inbound.PaymentCommandUseCase;
import com.ride.hailing.platform.payment.application.port.inbound.PaymentQueryUseCase;
import com.ride.hailing.platform.payment.application.port.outbound.GatewayDecision;
import com.ride.hailing.platform.payment.application.port.outbound.LedgerRepositoryPort;
import com.ride.hailing.platform.payment.application.port.outbound.PaymentEventPublisherPort;
import com.ride.hailing.platform.payment.application.port.outbound.PaymentGatewayPort;
import com.ride.hailing.platform.payment.application.port.outbound.PaymentRepositoryPort;
import com.ride.hailing.platform.payment.application.port.outbound.ProcessedMessagePort;
import com.ride.hailing.platform.payment.domain.event.PaymentEvent;
import com.ride.hailing.platform.payment.domain.exception.CaptureExceedsAuthorizationException;
import com.ride.hailing.platform.payment.domain.exception.PaymentNotFoundException;
import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;
import com.ride.hailing.platform.payment.domain.model.Money;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;
import com.ride.hailing.platform.payment.domain.model.PaymentStatus;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class PaymentService implements PaymentCommandUseCase, PaymentQueryUseCase {

    private static final String CAPTURE_EXCEEDS_AUTHORIZATION = "CAPTURE_EXCEEDS_AUTHORIZATION";
    
    private final PaymentRepositoryPort paymentRepositoryPort;
    private final LedgerRepositoryPort ledgerRepositoryPort;
    private final PaymentEventPublisherPort paymentEventPublisherPort;
    private final PaymentGatewayPort paymentGatewayPort;
    private final ProcessedMessagePort processedMessagePort;
    private final Clock clock;

    public PaymentService(PaymentRepositoryPort paymentRepositoryPort, LedgerRepositoryPort ledgerRepositoryPort,
            PaymentEventPublisherPort paymentEventPublisherPort, PaymentGatewayPort paymentGatewayPort,
            ProcessedMessagePort processedMessagePort, Clock clock) {
        this.paymentRepositoryPort = paymentRepositoryPort;
        this.ledgerRepositoryPort = ledgerRepositoryPort;
        this.paymentEventPublisherPort = paymentEventPublisherPort;
        this.paymentGatewayPort = paymentGatewayPort;
        this.processedMessagePort = processedMessagePort;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void authorize(UUID messageId, UUID tripId, UUID paymentMethodId, Money amount) {
        Objects.requireNonNull(messageId, "messageId must not be null");
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        if (!processedMessagePort.markProcessed(messageId)) {
            log.debug("Skipping duplicate AuthorizePayment messageId={}", messageId);
            return;
        }

        if (paymentRepositoryPort.findByTripId(tripId).isPresent()) {
            log.info("Payment already exists for tripId={}, skipping duplicate authorization", tripId);
            return;
        }

        Instant now = Instant.now(clock);
        GatewayDecision gatewayDecision = paymentGatewayPort.authorize(tripId, paymentMethodId, amount);

        Payment payment = gatewayDecision.approved() ? 
                Payment.authorize(tripId, paymentMethodId, amount, now) :
                Payment.decline(tripId, paymentMethodId, amount, gatewayDecision.declineReason(), now);
        saveAndPublish(payment);
    }

    @Override
    @Transactional
    public void capture(UUID messageId, UUID tripId, UUID authorizationId, Money amount) {
        Objects.requireNonNull(messageId, "messageId must not be null");
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(authorizationId, "authorizationId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        if (!processedMessagePort.markProcessed(messageId)) {
            log.debug("Skipping duplicate CapturePayment messageId={}", messageId);
            return;
        }

        Payment payment = findPayment(tripId, authorizationId);
        Instant now = Instant.now(clock);

        try {
            payment.capture(amount, now);
        } catch (CaptureExceedsAuthorizationException ex) {
            payment.failCapture(amount, CAPTURE_EXCEEDS_AUTHORIZATION, now);
            saveAndPublish(payment);
            return;
        }
        LedgerTransaction transaction = LedgerTransaction.forCapture(payment.getPaymentId(), amount, now);
        ledgerRepositoryPort.save(transaction);
        saveAndPublish(payment);
    }

    @Override
    @Transactional
    public void voidAuthorization(UUID messageId, UUID tripId, UUID authorizationId) {
        Objects.requireNonNull(messageId, "messageId must not be null");
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(authorizationId, "authorizationId must not be null");

        if (!processedMessagePort.markProcessed(messageId)) {
            log.debug("Skipping duplicate VoidAuthorization messageId={}", messageId);
            return;
        }

        Payment payment = findPayment(tripId, authorizationId);
        if (payment.getPaymentStatus() == PaymentStatus.VOIDED || 
                    payment.getPaymentStatus() == PaymentStatus.FAILED) {
            log.info("Payment {} is {}, void is a no-op", 
                            payment.getPaymentId(), payment.getPaymentStatus());
            return;
        }

        payment.voidAuthorization(Instant.now(clock));
        saveAndPublish(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public Payment getByTripId(UUID tripId) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        return paymentRepositoryPort.findByTripId(tripId)
                        .orElseThrow(() -> new PaymentNotFoundException("Payment not found for tripId: " + tripId));
    }

    private Payment findPayment(UUID tripId, UUID authorizationId) {
        Payment payment = paymentRepositoryPort.findById(PaymentId.of(authorizationId))
                    .orElseThrow(() -> new PaymentNotFoundException(authorizationId));
        if (!payment.getTripId().equals(tripId)) {
            throw new PaymentNotFoundException("Payment " + authorizationId + 
                                    " does not belong to trip " + tripId);
        }
        return payment;
    }

    private void saveAndPublish(Payment payment) {
        paymentRepositoryPort.save(payment);
        List<PaymentEvent> events = payment.pullDomainEvents();
        if (!events.isEmpty()) paymentEventPublisherPort.publish(events);
    }
}