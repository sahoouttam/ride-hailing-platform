package com.ride.hailing.platform.trip.domain.exception;

import com.ride.hailing.platform.trip.domain.model.TripId;
import com.ride.hailing.platform.trip.domain.model.TripStatus;

import java.util.Objects;

public class InvalidTripStateException extends RuntimeException {

    private final TripId tripId;
    private final TripStatus from;
    private final TripStatus to;

    public InvalidTripStateException(TripId tripId, TripStatus from, TripStatus to) {
        Objects.requireNonNull(tripId, "tripId must not be null");
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        super("Trip " + tripId + " cannot move from " + from + " to " + to);
        this.tripId = tripId;
        this.from = from;
        this.to = to;
    }

    public TripId tripId() {
        return tripId;
    }

    public TripStatus from() {
        return from;
    }

    public TripStatus to() {
        return to;
    }
}