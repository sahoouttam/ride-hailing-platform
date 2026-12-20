package com.ride.hailing.platform.trip.domain.model;

import java.util.Objects;

public record Waypoint(int sequence, WaypointType waypointType, Location location) {

    public Waypoint {
        if (sequence < 0) {
            throw new IllegalArgumentException("Sequence must be non-negative, got: " + sequence);
        }
        Objects.requireNonNull(waypointType, "Waypoint type must not be null");
        Objects.requireNonNull(location, "Location must not be null");
    }
}
