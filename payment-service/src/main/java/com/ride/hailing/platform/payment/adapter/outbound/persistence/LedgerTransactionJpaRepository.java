package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerTransactionJpaRepository 
                extends JpaRepository<LedgerTransactionJpaEntity, UUID> {
    
}
