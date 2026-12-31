package com.ride.hailing.platform.pricing.domain.model;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

public final class Money {

    private final long minorUnits;
    private final String currency;

    private Money(long minorUnits, String currency) {
        this.minorUnits = minorUnits;
        this.currency = currency;
    }

    public static Money ofMinor(long minorUnits, String currency) {
        Objects.requireNonNull(currency, "currency must not be null");
        if (minorUnits < 0) {
            throw new IllegalArgumentException("minorUnits must not be negative");
        }
        String normalized = currency.toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("currency must be a 3-letter code: " + currency);
        }
        return new Money(minorUnits, normalized);
    }

    public long getMinorUnits() {
        return minorUnits;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(minorUnits);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money other)) return false;
        return minorUnits == other.minorUnits && currency.equals(other.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(minorUnits, currency);
    }

    @Override
    public String toString() {
        return minorUnits + " " + currency;
    }
}