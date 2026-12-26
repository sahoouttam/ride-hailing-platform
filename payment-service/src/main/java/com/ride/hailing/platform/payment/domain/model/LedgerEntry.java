package com.ride.hailing.platform.payment.domain.model;

import java.util.Objects;
import java.util.UUID;

public final class LedgerEntry {
    
    private final UUID entryId;
    private final LedgerAccount ledgerAccount;
    private final EntryType entryType;
    private final Money amount;

    public LedgerEntry(UUID entryId, LedgerAccount ledgerAccount, EntryType entryType, Money amount) {
        this.entryId = Objects.requireNonNull(entryId, "entryId must not be null");
        this.ledgerAccount = Objects.requireNonNull(ledgerAccount, "account must not be null");
        this.entryType = Objects.requireNonNull(entryType, "type must not be null");
        this.amount = Objects.requireNonNull(amount, "amount must not be null");
        if (amount.getMinorUnits() <= 0) {
            throw new IllegalArgumentException("Ledger entry amount must be positive");
        }
    }

    public UUID getEntryId() {
        return entryId;
    }

    public LedgerAccount getLedgerAccount() {
        return ledgerAccount;
    }

    public EntryType getEntryType() {
        return entryType;
    }

    public Money getAmount() {
        return amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LedgerEntry that)) {
            return false;
        }
        return entryId.equals(that.entryId)
                && ledgerAccount == that.ledgerAccount
                && entryType == that.entryType
                && amount.equals(that.amount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entryId, ledgerAccount, entryType, amount);
    }

    @Override
    public String toString() {
        return "LedgerEntry[entryId=" + entryId
                + ", ledgerAccount=" + ledgerAccount
                + ", entryType=" + entryType
                + ", amount=" + amount + "]";
    }
}
