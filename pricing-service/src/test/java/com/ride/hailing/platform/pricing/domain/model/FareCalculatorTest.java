package com.ride.hailing.platform.pricing.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.Test;

public class FareCalculatorTest {
    
    private final FareCalculator fareCalculator = new FareCalculator();

    private RateCard rateCard(String surge) {
        return new RateCard(
                Money.ofMinor(5000, "INR"),
                Money.ofMinor(1200, "INR"),
                Money.ofMinor(200, "INR"),
                Money.ofMinor(8000, "INR"),
                new BigDecimal(surge));
    }

    @Test
    void combinesBaseDistanceAndTime() {
        Money fare = fareCalculator.calculate(rateCard("1.0"), 
            Distance.ofMeters(10_000), Duration.ofMinutes(20));
        assertThat(fare).isEqualTo(Money.ofMinor(21_000, "INR"));
    }

    @Test
    void appliesMinimumFareToShortTrips() {
        Money fare = fareCalculator.calculate(rateCard("1.0"), 
            Distance.ofMeters(1_000), Duration.ofMinutes(2));
        assertThat(fare).isEqualTo(Money.ofMinor(8_000, "INR"));
    }

    @Test
    void multipliesBySurge() {
        Money fare = fareCalculator.calculate(rateCard("1.5"), 
            Distance.ofMeters(10_000), Duration.ofMinutes(20));
        assertThat(fare).isEqualTo(Money.ofMinor(31_500, "INR"));
    }

    @Test
    void roundsHalfUpOnceAtTheEnd() {
        Money fare = fareCalculator.calculate(rateCard("1.0"), 
            Distance.ofMeters(3_333), Duration.ZERO);
        assertThat(fare).isEqualTo(Money.ofMinor(9_000, "INR"));
    }
}

