package com.ride.hailing.platform.payment.application.port.inbound;

import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Payment;

public interface PaymentQueryUseCase {
    
    Payment getByTripId(UUID tripId);
}