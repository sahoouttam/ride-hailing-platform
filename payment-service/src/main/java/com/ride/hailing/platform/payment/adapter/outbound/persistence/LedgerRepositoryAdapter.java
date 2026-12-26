package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.ride.hailing.platform.payment.application.port.outbound.LedgerRepositoryPort;
import com.ride.hailing.platform.payment.domain.model.LedgerEntry;
import com.ride.hailing.platform.payment.domain.model.LedgerTransaction;

@Component
public class LedgerRepositoryAdapter implements LedgerRepositoryPort {

    private final LedgerTransactionJpaRepository transactionJpaRepository;

    public LedgerRepositoryAdapter(LedgerTransactionJpaRepository transactionJpaRepository) {
        this.transactionJpaRepository = transactionJpaRepository;
    }

    @Override
    @Transactional
    public void save(LedgerTransaction ledgerTransaction) {
        Objects.requireNonNull(ledgerTransaction, "transaction must not be null");
        LedgerTransactionJpaEntity transactionJpaEntity = new LedgerTransactionJpaEntity(
            ledgerTransaction.getTransactionId(),
            ledgerTransaction.getPaymentId().value(),
            ledgerTransaction.getPostedAt());

        for (LedgerEntry ledgerEntry : ledgerTransaction.getLedgerEntries()) {
            LedgerEntryJpaEntity ledgerEntryJpaEntity = new LedgerEntryJpaEntity(
                ledgerEntry.getEntryId(),
                ledgerEntry.getLedgerAccount(),
                ledgerEntry.getEntryType(),
                ledgerEntry.getAmount().getMinorUnits(),
                ledgerEntry.getAmount().getCurrencyCode()
            );
            transactionJpaEntity.addEntry(ledgerEntryJpaEntity);
        }

        transactionJpaRepository.saveAndFlush(transactionJpaEntity);
    }
}
