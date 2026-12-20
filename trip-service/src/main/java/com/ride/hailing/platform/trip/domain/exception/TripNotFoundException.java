package com.ride.hailing.platform.trip.domain.exception;

import com.ride.hailing.platform.trip.domain.model.TripId;

public class TripNotFoundException extends RuntimeException {

    private final TripId tripId;

    public TripNotFoundException(TripId tripId) {
        super("Trip not found: " + tripId.value());
        this.tripId = tripId;
    }

    public TripId tripId() {
        return tripId;
    }
}