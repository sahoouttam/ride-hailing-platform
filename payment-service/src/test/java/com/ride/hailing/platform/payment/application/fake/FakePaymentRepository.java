package com.ride.hailing.platform.payment.application.fake;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import com.ride.hailing.platform.payment.application.port.outbound.PaymentRepositoryPort;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

public class FakePaymentRepository implements PaymentRepositoryPort {

    private final Map<PaymentId, Payment> byId = new ConcurrentHashMap<>();
    private final Map<UUID, Payment> byTripId = new ConcurrentHashMap<>();
    private final AtomicInteger saves = new AtomicInteger();

    @Override
    public void save(Payment payment) {
        byId.put(payment.getPaymentId(), payment);
        byTripId.put(payment.getTripId(), payment);
        saves.incrementAndGet();
    }

    @Override
    public Optional<Payment> findById(PaymentId paymentId) {
        return Optional.ofNullable(byId.get(paymentId));
    }

    @Override
    public Optional<Payment> findByTripId(UUID tripId) {
        return Optional.ofNullable(byTripId.get(tripId));
    }
    
    public int saveCount() {
        return saves.get();
    }
}