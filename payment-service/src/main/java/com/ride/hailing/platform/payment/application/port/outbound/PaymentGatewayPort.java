package com.ride.hailing.platform.payment.application.port.outbound;

import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Money;

public interface PaymentGatewayPort {
    
    GatewayDecision authorize(UUID idempotencyKey, UUID paymentMethodId, Money amount);
}