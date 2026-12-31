package com.ride.hailing.platform.pricing.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Distance {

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

    public static Distance haversine(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return new Distance(Math.round(EARTH_RADIUS_METERS * c));
    }

    public long getMeters() {
        return meters;
    }

    public BigDecimal kilometers() {
        return BigDecimal.valueOf(meters).divide(BigDecimal.valueOf(1000), 3, RoundingMode.HALF_UP);
    }

    public Distance plus(Distance other) {
        return new Distance(meters + other.meters);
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