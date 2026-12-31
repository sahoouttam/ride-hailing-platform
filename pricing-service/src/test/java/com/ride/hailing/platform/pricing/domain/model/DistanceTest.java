package com.ride.hailing.platform.pricing.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

public class DistanceTest {
    
    @Test
    void haversineBetweenTwoBengaluruPointsIsAboutFiveKilometers() {
        Distance distance = Distance.haversine(12.9716, 77.5946, 12.9352, 77.6245);
        assertThat(distance.getMeters()).isBetween(5_000L, 5_400L);
    }

    @Test
    void samePointIsZero() {
        Distance distance = Distance.haversine(12.9716, 77.5946, 12.9716, 77.5946);
        assertThat(distance.getMeters()).isZero();
    }

    @Test
    void convertsMetersToKilometers() {
        assertThat(Distance.ofMeters(3_333).kilometers())
                .isEqualByComparingTo("3.333");
    }

    @Test
    void rejectsNegativeMeters() {
        assertThatThrownBy(() -> Distance.ofMeters(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
