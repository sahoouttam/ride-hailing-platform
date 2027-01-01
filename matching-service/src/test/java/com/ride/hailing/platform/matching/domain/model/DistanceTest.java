package com.ride.hailing.platform.matching.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class DistanceTest {
    
    @Test
    void betweenTwoBengaluruPointsIsAboutFiveKilometers() {
        Distance distance = Distance.between(
            new GeoPoint(12.9716, 77.5946), new GeoPoint(12.9352, 77.6245)
        );
        assertThat(distance.getMeters()).isBetween(5_000L, 5_400L);
    }

    @Test
    void samePointIsZero() {
        GeoPoint point = new GeoPoint(12.9716, 77.5946);
        Distance distance = Distance.between(point, point);
        assertThat(distance.getMeters()).isZero();
    }

    @Test
    void distancesAreComparable() {
        assertThat(Distance.ofMeters(100)).isLessThan(Distance.ofMeters(200));
    }

    @Test
    void rejectsNegativeMeters() {
        assertThatThrownBy(() -> Distance.ofMeters(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void geoPointRejectsOutOfRangeCoordinates() {
        assertThatThrownBy(() -> new GeoPoint(91, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeoPoint(0, 181)).isInstanceOf(IllegalArgumentException.class);
    }
}
