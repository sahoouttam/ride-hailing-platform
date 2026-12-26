package com.ride.hailing.platform.payment.application.port.inbound;

import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Money;

public interface PaymentCommandUseCase {
    
    void authorize(UUID messageId, UUID tripId, UUID paymentMethodId, Money amount);

    void capture(UUID messageId, UUID tripId, UUID authorizationId, Money amount);

    void voidAuthorization(UUID messageId, UUID tripId, UUID authorizationId);
}