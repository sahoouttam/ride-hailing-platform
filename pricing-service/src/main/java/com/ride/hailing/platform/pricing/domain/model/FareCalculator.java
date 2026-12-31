package com.ride.hailing.platform.pricing.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Objects;

public final class FareCalculator {

    private static final BigDecimal SECONDS_PER_MINUTE = BigDecimal.valueOf(60);

    public Money calculate(RateCard rateCard, Distance distance, Duration duration) {
        Objects.requireNonNull(rateCard, "rateCard must not be null");
        Objects.requireNonNull(distance, "distance must not be null");
        Objects.requireNonNull(duration, "duration must not be null");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("duration must not be negative");
        }

        BigDecimal minutes = BigDecimal.valueOf(duration.getSeconds())
                .divide(SECONDS_PER_MINUTE, 4, RoundingMode.HALF_UP);

        BigDecimal total = rateCard.getBaseFare().toBigDecimal()
                .add(rateCard.getPerKm().toBigDecimal().multiply(distance.kilometers()))
                .add(rateCard.getPerMinute().toBigDecimal().multiply(minutes))
                .multiply(rateCard.getSurgeMultiplier());

        long rounded = total.setScale(0, RoundingMode.HALF_UP).longValueExact();
        long fare = Math.max(rounded, rateCard.getMinimumFare().getMinorUnits());
        return Money.ofMinor(fare, rateCard.getCurrency());
    }
}