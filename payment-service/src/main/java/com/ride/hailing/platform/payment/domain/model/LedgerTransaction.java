package com.ride.hailing.platform.payment.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class LedgerTransaction {
    
    private final UUID transactionId;
    private final PaymentId paymentId;
    private final List<LedgerEntry> ledgerEntries;
    private final Instant postedAt;

    public LedgerTransaction(UUID transactionId, PaymentId paymentId, 
                        List<LedgerEntry> ledgerEntries, Instant postedAt) {
        this.transactionId = Objects.requireNonNull(transactionId, "transactionId must not be null");
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId must not be null");
        Objects.requireNonNull(ledgerEntries, "entries must not be null");
        this.postedAt = Objects.requireNonNull(postedAt, "postedAt must not be null");

        if (ledgerEntries.size() < 2) {
            throw new IllegalArgumentException("Ledger transaction must have at least 2 entries");
        }

        String currency = ledgerEntries.get(0).getAmount().getCurrencyCode();
        long debitTotal = 0;
        long creditTotal = 0;

        for (LedgerEntry entry : ledgerEntries) {
            if (!currency.equals(entry.getAmount().getCurrencyCode())) {
                throw new IllegalArgumentException("Mixed currencies in ledger transaction: " 
                        + currency + " vs " + entry.getAmount().getCurrencyCode());
            }
            if (entry.getEntryType() == EntryType.DEBIT) {
                debitTotal = Math.addExact(debitTotal, entry.getAmount().getMinorUnits());
            } else {
                creditTotal = Math.addExact(creditTotal, entry.getAmount().getMinorUnits());
            }
        }

        if (debitTotal != creditTotal) {
            throw new IllegalArgumentException("Unbalanced ledger transaction: debits=" 
                        + debitTotal + " credits=" + creditTotal);
        }
        this.ledgerEntries = List.copyOf(ledgerEntries);
    }

    public static LedgerTransaction forCapture(PaymentId paymentId, Money amount, Instant postedAt) {
        Objects.requireNonNull(amount, "amount must not be null");
        if (amount.getMinorUnits() <= 0) {
            throw new IllegalArgumentException("Capture amount must be positive");
        }
        List<LedgerEntry> ledgerEntries = List.of(
            new LedgerEntry(UUID.randomUUID(), LedgerAccount.PSP_CLEARING, EntryType.DEBIT, amount),
            new LedgerEntry(UUID.randomUUID(), LedgerAccount.PLATFORM_REVENUE, EntryType.CREDIT, amount)
        );
        return new LedgerTransaction(UUID.randomUUID(), paymentId, ledgerEntries, postedAt);
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public PaymentId getPaymentId() {
        return paymentId;
    }

    public List<LedgerEntry> getLedgerEntries() {
        return ledgerEntries;
    }

    public Instant getPostedAt() {
        return postedAt;
    }

    
}
