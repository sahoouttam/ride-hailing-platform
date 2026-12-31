package com.ride.hailing.platform.pricing.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

public final class RateCard {

    private final Money baseFare;
    private final Money perKm;
    private final Money perMinute;
    private final Money minimumFare;
    private final BigDecimal surgeMultiplier;

    public RateCard(Money baseFare, Money perKm, Money perMinute, Money minimumFare,
                    BigDecimal surgeMultiplier) {
        this.baseFare = Objects.requireNonNull(baseFare, "baseFare must not be null");
        this.perKm = Objects.requireNonNull(perKm, "perKm must not be null");
        this.perMinute = Objects.requireNonNull(perMinute, "perMinute must not be null");
        this.minimumFare = Objects.requireNonNull(minimumFare, "minimumFare must not be null");
        this.surgeMultiplier = Objects.requireNonNull(surgeMultiplier, "surgeMultiplier must not be null");

        String currency = baseFare.getCurrency();
        if (!currency.equals(perKm.getCurrency())
                || !currency.equals(perMinute.getCurrency())
                || !currency.equals(minimumFare.getCurrency())) {
            throw new IllegalArgumentException("All rate card amounts must use the same currency");
        }
        if (surgeMultiplier.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("surgeMultiplier must be at least 1.0");
        }
    }

    public Money getBaseFare() {
        return baseFare;
    }

    public Money getPerKm() {
        return perKm;
    }

    public Money getPerMinute() {
        return perMinute;
    }

    public Money getMinimumFare() {
        return minimumFare;
    }

    public BigDecimal getSurgeMultiplier() {
        return surgeMultiplier;
    }

    public String getCurrency() {
        return baseFare.getCurrency();
    }
}