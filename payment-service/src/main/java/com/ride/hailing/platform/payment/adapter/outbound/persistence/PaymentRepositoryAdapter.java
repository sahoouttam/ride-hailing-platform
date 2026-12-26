package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.payment.application.port.outbound.PaymentRepositoryPort;
import com.ride.hailing.platform.payment.domain.model.Payment;
import com.ride.hailing.platform.payment.domain.model.PaymentId;

@Component
public class PaymentRepositoryAdapter implements PaymentRepositoryPort {

    private final PaymentJpaRepository paymentJpaRepository;
    private final PaymentMapper paymentMapper;

    public PaymentRepositoryAdapter(PaymentJpaRepository paymentJpaRepository, 
                                    PaymentMapper paymentMapper) {
        this.paymentJpaRepository = paymentJpaRepository;
        this.paymentMapper = paymentMapper;
    }

    @Override
    @Transactional
    public void save(Payment payment) {
        Objects.requireNonNull(payment, "payment must not be null");
        PaymentJpaEntity paymentJpaEntity = paymentJpaRepository
                            .findById(payment.getPaymentId().value())
                            .map(existing -> paymentMapper.updateEntity(existing, payment))
                            .orElseGet(() -> paymentMapper.toEntity(payment));
        paymentJpaRepository.saveAndFlush(paymentJpaEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Payment> findById(PaymentId id) {
        Objects.requireNonNull(id, "id must not be null");
        return paymentJpaRepository.findById(id.value())
                            .map(entity -> paymentMapper.toDomain(entity));
    }

    @Override
    @Transactional
    public Optional<Payment> findByTripId(UUID tripId) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        return paymentJpaRepository.findByTripId(tripId)
                            .map(entity -> paymentMapper.toDomain(entity));
    }
    
}
