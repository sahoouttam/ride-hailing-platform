package com.ride.hailing.platform.payment.application.fake;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.ride.hailing.platform.payment.application.port.outbound.LedgerRepositoryPort;
import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;

public class FakeLedgerRepository implements LedgerRepositoryPort {

    private final List<LedgerTransaction> transactions = new ArrayList<>();

    @Override
    public void save(LedgerTransaction ledgerTransaction) {
        transactions.add(ledgerTransaction);
    }
    
    public List<LedgerTransaction> savedTransactions() {
        return Collections.unmodifiableList(transactions);
    }
}