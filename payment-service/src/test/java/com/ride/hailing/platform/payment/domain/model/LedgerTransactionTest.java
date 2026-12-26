package com.ride.hailing.platform.payment.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

public class LedgerTransactionTest {

    private static final Instant NOW = Instant.parse("2026-12-25T10:10:00Z");

    @Test
    void captureTransactionBalances() {
        PaymentId paymentId = PaymentId.newId();
        Money amount = Money.ofMinor(27_500L, "USD");

        LedgerTransaction transaction = LedgerTransaction.forCapture(paymentId, amount, NOW);
        assertThat(transaction.getLedgerEntries().size()).isEqualTo(2);
        
        long debits = transaction.getLedgerEntries()
                        .stream()
                        .filter(ledgerEntry -> ledgerEntry.getEntryType() == EntryType.DEBIT)
                        .mapToLong(ledgerEntry -> ledgerEntry.getAmount().getMinorUnits())
                        .reduce(0L, Long::sum);
        long credits = transaction.getLedgerEntries()
                        .stream()
                        .filter(ledgerEntry -> ledgerEntry.getEntryType() == EntryType.CREDIT)
                        .mapToLong(ledgerEntry -> ledgerEntry.getAmount().getMinorUnits())
                        .reduce(0L, Long::sum);

        assertThat(debits).isEqualTo(credits);
        assertThat(debits).isEqualTo(27_500L);
    }

    @Test
    void unbalancedEntriesAreRejected() {
        PaymentId paymentId = PaymentId.newId();
        List<LedgerEntry> entries = List.of(
            new LedgerEntry(UUID.randomUUID(), LedgerAccount.PSP_CLEARING, EntryType.DEBIT,  Money.ofMinor(10_000L, "USD")),
            new LedgerEntry(UUID.randomUUID(), LedgerAccount.PLATFORM_REVENUE, EntryType.CREDIT, Money.ofMinor(9_000L, "USD"))
        );

        assertThatThrownBy(() -> new LedgerTransaction(UUID.randomUUID(), paymentId, entries, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mixedCurrenciesAreRejected() {
        PaymentId paymentId = PaymentId.newId();
        List<LedgerEntry> mixed = List.of(
                new LedgerEntry(UUID.randomUUID(), LedgerAccount.PSP_CLEARING, EntryType.DEBIT, Money.ofMinor(10_000L, "USD")),
                new LedgerEntry(UUID.randomUUID(), LedgerAccount.PLATFORM_REVENUE, EntryType.CREDIT, Money.ofMinor(10_000L, "EUR"))
        );

        assertThatThrownBy(() -> new LedgerTransaction(UUID.randomUUID(), paymentId, mixed, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}