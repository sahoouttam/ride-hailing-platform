package com.ride.hailing.platform.matching.domain.model;

import java.util.Objects;

public final class Distance implements Comparable<Distance> {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private final long meters;

    private Distance(long meters) {
        this.meters = meters;
    }

    public static Distance ofMeters(long meters) {
        if (meters < 0) {
            throw new IllegalArgumentException("meters must not be negative");
        }
        return new Distance(meters);
    }

    public static Distance between(GeoPoint from, GeoPoint to) {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");

        double dLat = Math.toRadians(to.latitude() - from.latitude());
        double dLon = Math.toRadians(to.longitude() - from.longitude());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(from.latitude())) * Math.cos(Math.toRadians(to.latitude()))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return new Distance(Math.round(EARTH_RADIUS_METERS * c));
    }

    public long getMeters() {
        return meters;
    }

    @Override
    public int compareTo(Distance other) {
        return Long.compare(meters, other.meters);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Distance other && meters == other.meters;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(meters);
    }

    @Override
    public String toString() {
        return meters + " m";
    }
}