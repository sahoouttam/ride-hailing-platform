package com.ride.hailing.platform.matching.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

public class DriverLocationTest {
    
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final GeoPoint POINT = new GeoPoint(12.9716, 77.5946);

    @Test
    void locationWithinMaxAgeIsFresh() {
        DriverLocation location = new DriverLocation(
            UUID.randomUUID(), POINT, NOW.minusSeconds(10));
        assertThat(location.isFresh(NOW, Duration.ofSeconds(30))).isTrue();
    }

    @Test
    void locationExactlyAtMaxAgeIsStillFresh() {
        DriverLocation location = new DriverLocation(
            UUID.randomUUID(), POINT, NOW.minusSeconds(30));
        assertThat(location.isFresh(NOW, Duration.ofSeconds(30))).isTrue();
    }

    @Test
    void olderLocationIsStale() {
        DriverLocation location = new DriverLocation(
            UUID.randomUUID(), POINT, NOW.minusSeconds(51));
        assertThat(location.isFresh(NOW, Duration.ofSeconds(50))).isFalse();
    }
}

