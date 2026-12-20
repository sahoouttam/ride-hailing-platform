package com.ride.hailing.platform.trip.domain.model;

import java.util.Objects;
import java.util.UUID;

public record TripId(UUID value) {

    public TripId {
        Objects.requireNonNull(value, "TripId value must not be null");
    }

    public static TripId newId() {
        return new TripId(UUID.randomUUID());
    }

    public static TripId of(UUID value) {
        return new TripId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}