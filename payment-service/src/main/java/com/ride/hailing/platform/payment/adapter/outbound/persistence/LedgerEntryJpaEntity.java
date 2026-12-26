package com.ride.hailing.platform.payment.adapter.outbound.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

import com.ride.hailing.platform.payment.domain.model.EntryType;
import com.ride.hailing.platform.payment.domain.model.LedgerAccount;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntryJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, updatable = false)
    private LedgerTransactionJpaEntity transaction;

    @Enumerated(EnumType.STRING)
    @Column(name = "account", nullable = false, length = 64)
    private LedgerAccount account;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 16)
    private EntryType entryType;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    protected LedgerEntryJpaEntity() {
    }

    public LedgerEntryJpaEntity(UUID id, LedgerAccount account, EntryType entryType,
            long amountMinor, String currency) {
        this.id = id;
        this.account = account;
        this.entryType = entryType;
        this.amountMinor = amountMinor;
        this.currency = currency;
    }

    public UUID getId() {
        return id;
    }

    public LedgerTransactionJpaEntity getTransaction() {
        return transaction;
    }

    public void setTransaction(LedgerTransactionJpaEntity transaction) {
        this.transaction = transaction;
    }

    public LedgerAccount getAccount() {
        return account;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public long getAmountMinor() {
        return amountMinor;
    }

    public String getCurrency() {
        return currency;
    }
}