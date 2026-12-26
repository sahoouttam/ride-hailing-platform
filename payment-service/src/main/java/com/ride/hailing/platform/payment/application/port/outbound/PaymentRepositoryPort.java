package com.ride.hailing.platform.payment.application.port.outbound;

import java.util.Optional;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

public interface PaymentRepositoryPort {
    
    void save(Payment payment);

    Optional<Payment> findById(PaymentId paymentId);

    Optional<Payment> findByTripId(UUID tripId);
}