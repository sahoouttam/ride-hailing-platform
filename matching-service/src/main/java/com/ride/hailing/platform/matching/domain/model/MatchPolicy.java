package com.ride.hailing.platform.matching.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

public final class MatchPolicy {

    private static final Comparator<MatchCandidate> NEAREST_FIRST = Comparator
            .comparing(MatchCandidate::distance)
            .thenComparing(candidate -> candidate.driver().driverId());

    private final Distance searchRadius;
    private final Duration maxLocationAge;

    public MatchPolicy(Distance searchRadius, Duration maxLocationAge) {
        this.searchRadius = Objects.requireNonNull(searchRadius, "searchRadius must not be null");
        this.maxLocationAge = Objects.requireNonNull(maxLocationAge, "maxLocationAge must not be null");
        if (maxLocationAge.isNegative() || maxLocationAge.isZero()) {
            throw new IllegalArgumentException("maxLocationAge must be positive");
        }
    }

    public Optional<MatchCandidate> selectNearest(GeoPoint pickup, Iterable<DriverLocation> drivers,
                                                  Predicate<UUID> isEligible, Instant now) {
        Objects.requireNonNull(pickup, "pickup must not be null");
        Objects.requireNonNull(drivers, "drivers must not be null");
        Objects.requireNonNull(isEligible, "isEligible must not be null");
        Objects.requireNonNull(now, "now must not be null");

        MatchCandidate best = null;
        for (DriverLocation driver : drivers) {
            if (!driver.isFresh(now, maxLocationAge) || !isEligible.test(driver.driverId())) {
                continue;
            }
            Distance distance = Distance.between(pickup, driver.position());
            if (distance.compareTo(searchRadius) > 0) {
                continue;
            }
            MatchCandidate candidate = new MatchCandidate(driver, distance);
            if (best == null || NEAREST_FIRST.compare(candidate, best) < 0) {
                best = candidate;
            }
        }
        return Optional.ofNullable(best);
    }
}