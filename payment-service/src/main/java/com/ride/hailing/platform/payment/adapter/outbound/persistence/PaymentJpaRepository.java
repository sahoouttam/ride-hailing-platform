package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentJpaRepository extends JpaRepository<PaymentJpaEntity, UUID> {
    
    Optional<PaymentJpaEntity> findByTripId(UUID tripId);
}
