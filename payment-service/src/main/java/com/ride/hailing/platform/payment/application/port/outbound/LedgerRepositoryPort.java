package com.ride.hailing.platform.payment.application.port.outbound;

import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;

public interface LedgerRepositoryPort {
    
    void save(LedgerTransaction ledgerTransaction);
}