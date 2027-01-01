package com.ride.hailing.platform.matching.domain.model;

import java.util.Objects;

public record MatchCandidate(DriverLocation driver, Distance distance) {

    public MatchCandidate {
        Objects.requireNonNull(driver, "driver must not be null");
        Objects.requireNonNull(distance, "distance must not be null");
    }
}