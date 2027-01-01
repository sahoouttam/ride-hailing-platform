package com.ride.hailing.platform.matching.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

public class MatchPolicyTest {
    
    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");
    private static final GeoPoint PICKUP = new GeoPoint(12.9716, 77.5946);
    private static final GeoPoint NEAR = new GeoPoint(12.9726, 77.5946);       // ~110 m
    private static final GeoPoint MID = new GeoPoint(12.9800, 77.6000);        // ~1.1 km
    private static final GeoPoint FAR = new GeoPoint(12.9352, 77.6245);        // ~5.2 km, outside 5 km

    private static final UUID DRIVER_1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID DRIVER_2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID DRIVER_3 = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private final MatchPolicy policy = new MatchPolicy(Distance.ofMeters(5_000), Duration.ofSeconds(30));

    private DriverLocation driver(UUID id, GeoPoint position, long secondsAgo) {
        return new DriverLocation(id, position, NOW.minusSeconds(secondsAgo));
    }

    @Test
    void picksTheNearestDriver() {
        List<DriverLocation> locations = List.of(driver(DRIVER_1, MID, 5), 
                driver(DRIVER_2, NEAR, 5), driver(DRIVER_3, MID, 5));
        MatchCandidate candidate = policy.selectNearest(PICKUP, locations, id -> true, NOW).orElseThrow();
        assertThat(candidate.driver().driverId()).isEqualTo(DRIVER_2);
        assertThat(candidate.distance().getMeters()).isLessThan(200);
    }

    @Test
    void ignoresDriversOutsideTheSearchRadius() {
        List<DriverLocation> locations = List.of(driver(DRIVER_1, FAR, 5));
        assertThat(policy.selectNearest(PICKUP, locations, id -> true, NOW)).isEmpty();
    }

    @Test
    void ignoresDriversWithStaleLocations() {
        List<DriverLocation> locations = List.of(
            driver(DRIVER_1, NEAR, 31), driver(DRIVER_2, MID, 5));
        MatchCandidate candidate = policy.selectNearest(PICKUP, locations, id -> true, NOW).orElseThrow();
        assertThat(candidate.driver().driverId()).isEqualTo(DRIVER_2);
    }

     @Test
    void ignoresIneligibleDrivers() {
        List<DriverLocation> locations = List.of(
            driver(DRIVER_1, NEAR, 5), driver(DRIVER_2, MID, 5));
        Set<UUID> unavailable = Set.of(DRIVER_1);
        MatchCandidate candidate = policy.selectNearest(PICKUP, locations, id -> !unavailable.contains(id), NOW)
                                        .orElseThrow();
        assertThat(candidate.driver().driverId()).isEqualTo(DRIVER_2);
    }

    @Test
    void tiesGoToTheLowestDriverId() {
        List<DriverLocation> locations = List.of(
            driver(DRIVER_2, NEAR, 5), driver(DRIVER_1, NEAR, 5));
        MatchCandidate candidate = policy.selectNearest(PICKUP, locations, id -> true, NOW).orElseThrow();
        assertThat(candidate.driver().driverId()).isEqualTo(DRIVER_1);
    }

    @Test
    void noDriversMeansNoMatch() {
        assertThat(policy.selectNearest(PICKUP, List.of(), id -> true, NOW)).isEmpty();
    }

    @Test
    void rejectsANonPositiveLocationAge() {
        assertThatThrownBy(() -> new MatchPolicy(Distance.ofMeters(5_000), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
