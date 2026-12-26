package com.ride.hailing.platform.payment.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Objects;

public final class Money {

    private final long minorUnits;
    private final String currencyCode;

    public Money(long minorUnits, String currencyCode) {
        Objects.requireNonNull(currencyCode, "currencyCode must not be null");
        String normalized = currencyCode.trim().toUpperCase();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("currencyCode must not be blank");
        }
        Currency.getInstance(normalized);
        this.minorUnits = minorUnits;
        this.currencyCode = normalized;
    }

    public static Money ofMinor(long minorUnits, String currencyCode) {
        return new Money(minorUnits, currencyCode);
    }

    public static Money ofMajor(BigDecimal amount, String currencyCode) {
        Objects.requireNonNull(amount, "amount must not be null");
        Currency currency = Currency.getInstance(currencyCode.trim().toUpperCase());
        long minor = amount.setScale(currency.getDefaultFractionDigits(), RoundingMode.HALF_UP)
                .movePointRight(currency.getDefaultFractionDigits())
                .longValueExact();
        return new Money(minor, currency.getCurrencyCode());
    }

    public long getMinorUnits() {
        return minorUnits;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public BigDecimal asMajor() {
        Currency currency = Currency.getInstance(currencyCode);
        return BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits());
    }

    public void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other money must not be null");
        if (!this.currencyCode.equals(other.currencyCode)) {
            throw new IllegalArgumentException(
                    "Currency mismatch: " + this.currencyCode + " vs " + other.currencyCode);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Money money)) {
            return false;
        }
        return minorUnits == money.minorUnits && currencyCode.equals(money.currencyCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(minorUnits, currencyCode);
    }

    @Override
    public String toString() {
        return "Money[minorUnits=" + minorUnits + ", currencyCode=" + currencyCode + "]";
    }
}