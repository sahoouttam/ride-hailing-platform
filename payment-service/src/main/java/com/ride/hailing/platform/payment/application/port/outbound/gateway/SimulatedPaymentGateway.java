package com.ride.hailing.platform.payment.application.port.outbound.gateway;

import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.ride.hailing.platform.payment.application.port.outbound.GatewayDecision;
import com.ride.hailing.platform.payment.application.port.outbound.PaymentGatewayPort;
import com.ride.hailing.platform.payment.domain.model.Money;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class SimulatedPaymentGateway implements PaymentGatewayPort {

    private static final String DECLINE_PREFIX = "00000000";
    private static final String DECLINE_REASON = "CARD_DECLINED";

    @Override
    public GatewayDecision authorize(UUID idempotencyKey, UUID paymentMethodId, Money amount) {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(paymentMethodId, "paymentMethodId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        if (paymentMethodId.toString().startsWith(DECLINE_PREFIX)) {
            log.info("Simulated gateway declined idempotencyKey={} paymentMethodId={}",
                    idempotencyKey, paymentMethodId);
            return GatewayDecision.declined(DECLINE_REASON);
        }

        log.info("Simulated gateway approved idempotencyKey={} amount={}", idempotencyKey, amount);
        return GatewayDecision.approve();
    }
    
}
