package com.ride.hailing.platform.trip.domain.model;

import java.util.EnumSet;
import java.util.Set;

public enum TripStatus {
    REQUESTED, 
    FARE_ESTIMATED, 
    PAYMENT_AUTHORIZED, 
    DRIVER_RESERVED, 
    CONFIRMED, IN_PROGRESS, 
    COMPLETED, 
    CANCELLED, 
    FAILED;

    private static final Set<TripStatus> TERMINAL = EnumSet.of(COMPLETED, CANCELLED, FAILED);

    public boolean canTransitionTo(TripStatus next) {
        if (next == null) return false;

        return switch (this) {
            case REQUESTED -> EnumSet.of(FARE_ESTIMATED, CANCELLED, FAILED).contains(next);
            case FARE_ESTIMATED -> EnumSet.of(PAYMENT_AUTHORIZED, CANCELLED, FAILED).contains(next);
            case PAYMENT_AUTHORIZED -> EnumSet.of(DRIVER_RESERVED, CANCELLED, FAILED).contains(next);
            case DRIVER_RESERVED -> EnumSet.of(PAYMENT_AUTHORIZED, CONFIRMED, CANCELLED, FAILED).contains(next);
            case CONFIRMED -> EnumSet.of(IN_PROGRESS, CANCELLED, FAILED).contains(next);
            case IN_PROGRESS -> EnumSet.of(COMPLETED, CANCELLED, FAILED).contains(next);
            case COMPLETED, CANCELLED, FAILED -> false;
        };
    }

    public boolean isTerminal() {
        return TERMINAL.contains(this);
    }
}


